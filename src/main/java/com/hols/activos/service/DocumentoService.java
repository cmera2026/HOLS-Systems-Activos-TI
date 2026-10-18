package com.hols.activos.service;

import com.hols.activos.config.UsuarioActual;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.dao.ArchivoDAO;
import com.hols.activos.dao.AsignacionDAO;
import com.hols.activos.dao.DocumentoDAO;
import com.hols.activos.dao.EquipoDAO;
import com.hols.activos.dao.TipoDocumentoDAO;
import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.exception.ReglaNegocioException;
import com.hols.activos.model.Documento;
import com.hols.activos.model.Equipo;
import com.hols.activos.model.TipoDocumento;
import com.hols.activos.model.dto.DocumentoDTO.ArchivoDescarga;
import com.hols.activos.model.dto.DocumentoDTO.ArchivoEntrante;
import com.hols.activos.model.dto.DocumentoDTO.Subida;
import com.hols.activos.model.dto.EquipoDTO.DocumentoItem;
import com.hols.activos.util.Textos;
import com.hols.activos.util.TipoArchivo;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.UUID;

/**
 * Documentos de los equipos (CU-05, CU-06). Primero se guarda el archivo y
 * luego la fila; si la fila falla se borra el archivo para no dejar basura.
 */
@Service
@Transactional
public class DocumentoService {

    private static final Logger log = LoggerFactory.getLogger(DocumentoService.class);
    private static final int LARGO_MAXIMO_NOMBRE = 100;
    private static final int LARGO_MAXIMO_DESCRIPCION = 255;

    private final DocumentoDAO documentoDAO;
    private final EquipoDAO equipoDAO;
    private final AsignacionDAO asignacionDAO;
    private final TipoDocumentoDAO tipoDocumentoDAO;
    private final ArchivoDAO archivoDAO;
    private final ContextoOperacion contexto;

    public DocumentoService(DocumentoDAO documentoDAO, EquipoDAO equipoDAO, AsignacionDAO asignacionDAO,
                            TipoDocumentoDAO tipoDocumentoDAO, ArchivoDAO archivoDAO, ContextoOperacion contexto) {
        this.documentoDAO = documentoDAO;
        this.equipoDAO = equipoDAO;
        this.asignacionDAO = asignacionDAO;
        this.tipoDocumentoDAO = tipoDocumentoDAO;
        this.archivoDAO = archivoDAO;
        this.contexto = contexto;
    }

    /** CU-05. El tipo se valida por el contenido del archivo, no por su extensión. */
    public DocumentoItem subir(Integer idEquipo, Subida datos, ArchivoEntrante archivo) {
        TipoArchivo tipo = validarArchivo(archivo.contenido());
        String descripcion = Textos.limpio(datos.descripcion());
        if (descripcion != null && descripcion.length() > LARGO_MAXIMO_DESCRIPCION) {
            throw new ReglaNegocioException(CodigoError.DATOS_INVALIDOS, "La descripción admite hasta 255 caracteres.");
        }
        UsuarioActual usuario = contexto.paraEscritura();
        Equipo equipo = equipoDAO.findByIdEquipoAndIdEmpresaSoporte(idEquipo, usuario.idEmpresaSoporte())
                .orElseThrow(() -> new RecursoNoEncontradoException("Equipo", idEquipo));
        TipoDocumento tipoDocumento = tipoDocumentoDAO.findById(datos.idTipoDocumento())
                .orElseThrow(() -> new ReglaNegocioException(CodigoError.DATOS_INVALIDOS,
                        "El tipo de documento " + datos.idTipoDocumento() + " no existe."));
        validarAsignacionDelEquipo(datos.idAsignacion(), idEquipo);

        Documento documento = guardar(equipo, datos.idAsignacion(), tipoDocumento,
                nombreSeguro(archivo.nombreOriginal(), tipo), tipo, archivo.contenido(), descripcion,
                usuario.idUsuario());
        return DocumentoItem.desde(documento);
    }

    /**
     * Guarda un documento que generó el propio sistema (por ejemplo el acta en PDF).
     * Debe llamarse dentro de una transacción que ya pasó por paraEscritura().
     */
    public DocumentoItem registrarGenerado(Equipo equipo, Integer idAsignacion, String codigoTipo, String nombre,
                                           byte[] contenido, String descripcion, Integer idUsuario) {
        TipoArchivo tipo = validarArchivo(contenido);
        TipoDocumento tipoDocumento = tipoDocumentoDAO.findByCodigo(codigoTipo)
                .orElseThrow(() -> new IllegalStateException("Falta el tipo de documento " + codigoTipo));
        Documento documento = guardar(equipo, idAsignacion, tipoDocumento, nombreSeguro(nombre, tipo), tipo,
                contenido, descripcion, idUsuario);
        return DocumentoItem.desde(documento);
    }

    /** CU-06. Solo se entrega si el documento es de un equipo de la empresa del usuario. */
    @Transactional(readOnly = true)
    public ArchivoDescarga descargar(Integer idDocumento) {
        Documento documento = documentoDAO.findByIdDocumentoAndEquipoIdEmpresaSoporte(idDocumento, contexto.empresa())
                .orElseThrow(() -> new RecursoNoEncontradoException("Documento", idDocumento));
        byte[] contenido = archivoDAO.leer(documento.getRutaArchivo()).orElseThrow(() -> {
            log.error("El documento {} apunta a un archivo que no existe: {}", idDocumento, documento.getRutaArchivo());
            return new RecursoNoEncontradoException("Archivo del documento", idDocumento);
        });
        return new ArchivoDescarga(documento.getNombreArchivo(), documento.getTipoMime(), contenido);
    }

    private Documento guardar(Equipo equipo, Integer idAsignacion, TipoDocumento tipoDocumento, String nombre,
                              TipoArchivo tipo, byte[] contenido, String descripcion, Integer idUsuario) {
        // La ruta empieza por el tenant: los archivos de dos empresas nunca se mezclan
        String ruta = "tenant-%d/equipos/%d/%s-%s".formatted(
                equipo.getIdEmpresaSoporte(), equipo.getIdEquipo(), UUID.randomUUID(), nombre);

        Documento documento = new Documento();
        documento.setEquipo(equipo);
        documento.setIdAsignacion(idAsignacion);
        documento.setTipoDocumento(tipoDocumento);
        documento.setNombreArchivo(nombre);
        documento.setRutaArchivo(ruta);
        documento.setTipoMime(tipo.mime());
        documento.setTamanoBytes(contenido.length);
        documento.setDescripcion(descripcion);
        documento.setIdUsuarioSubida(idUsuario);

        archivoDAO.guardar(ruta, contenido);
        borrarSiSeRevierte(ruta);
        try {
            Documento guardado = documentoDAO.saveAndFlush(documento);
            log.info("Documento {} ({}, {} bytes) guardado para el equipo {}",
                    guardado.getIdDocumento(), tipoDocumento.getCodigo(), contenido.length, equipo.getIdEquipo());
            return guardado;
        } catch (RuntimeException e) {
            archivoDAO.eliminar(ruta);
            throw e;
        }
    }

    /** Si la transacción termina en rollback (aunque sea más adelante), el archivo sobra. */
    private void borrarSiSeRevierte(String ruta) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int estado) {
                if (estado == STATUS_ROLLED_BACK) {
                    archivoDAO.eliminar(ruta);
                }
            }
        });
    }

    private void validarAsignacionDelEquipo(Integer idAsignacion, Integer idEquipo) {
        if (idAsignacion == null) {
            return;
        }
        boolean esDelEquipo = asignacionDAO.findById(idAsignacion)
                .map(a -> a.getEquipo().getIdEquipo().equals(idEquipo))
                .orElse(false);
        if (!esDelEquipo) {
            throw new ReglaNegocioException("La asignación " + idAsignacion + " no corresponde a este equipo.");
        }
    }

    private static TipoArchivo validarArchivo(byte[] contenido) {
        if (contenido == null || contenido.length == 0) {
            throw new ReglaNegocioException(CodigoError.DATOS_INVALIDOS, "El archivo está vacío.");
        }
        if (contenido.length > TipoArchivo.TAMANO_MAXIMO) {
            throw new ReglaNegocioException(CodigoError.DATOS_INVALIDOS, "El archivo supera los 10 MB.");
        }
        return TipoArchivo.detectar(contenido)
                .orElseThrow(() -> new ReglaNegocioException(CodigoError.DATOS_INVALIDOS,
                        "Solo se aceptan archivos PDF, JPG o PNG."));
    }

    /**
     * Deja solo letras, números, punto, guion y guion bajo, y pone la extensión
     * que corresponde al contenido real del archivo.
     */
    static String nombreSeguro(String original, TipoArchivo tipo) {
        String base = StringUtils.defaultIfBlank(original, "documento");
        base = base.replace('\\', '/');
        base = base.substring(base.lastIndexOf('/') + 1);
        int punto = base.lastIndexOf('.');
        if (punto > 0) {
            base = base.substring(0, punto);
        }
        base = StringUtils.stripAccents(base).replaceAll("[^A-Za-z0-9._-]+", "_").replaceAll("^[._]+", "");
        base = StringUtils.defaultIfBlank(StringUtils.left(base, LARGO_MAXIMO_NOMBRE), "documento");
        return base + "." + tipo.extension();
    }
}
