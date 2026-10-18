package com.hols.activos.service;

import com.hols.activos.config.UsuarioActual;
import com.hols.activos.dao.AsignacionDAO;
import com.hols.activos.dao.EmpresaSoporteDAO;
import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.model.Asignacion;
import com.hols.activos.model.Colaborador;
import com.hols.activos.model.EmpresaSoporte;
import com.hols.activos.model.Equipo;
import com.hols.activos.model.Modelo;
import com.hols.activos.util.ActaPdfGenerator;
import com.hols.activos.util.ActaPdfGenerator.DatosActa;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;

/**
 * Acta de entrega de una asignación (CU-08). Se arma al vuelo con los datos
 * actuales; con guardar = true además queda como documento ACTA_ENTREGA del equipo.
 */
@Service
@Transactional
public class ActaService {

    private static final Logger log = LoggerFactory.getLogger(ActaService.class);
    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");
    private static final String TIPO_ACTA = "ACTA_ENTREGA";

    public record ActaPdf(String numero, byte[] contenido) {
    }

    private final AsignacionDAO asignacionDAO;
    private final EmpresaSoporteDAO empresaDAO;
    private final QrService qrService;
    private final ActaPdfGenerator generador;
    private final DocumentoService documentoService;
    private final ContextoOperacion contexto;

    public ActaService(AsignacionDAO asignacionDAO, EmpresaSoporteDAO empresaDAO, QrService qrService,
                       ActaPdfGenerator generador, DocumentoService documentoService, ContextoOperacion contexto) {
        this.asignacionDAO = asignacionDAO;
        this.empresaDAO = empresaDAO;
        this.qrService = qrService;
        this.generador = generador;
        this.documentoService = documentoService;
        this.contexto = contexto;
    }

    public ActaPdf generar(Integer idAsignacion, boolean guardar) {
        UsuarioActual usuario = guardar ? contexto.paraEscritura() : contexto.usuario();
        Asignacion asignacion = asignacionDAO
                .findParaActaByIdAsignacionAndEquipoIdEmpresaSoporte(idAsignacion, usuario.idEmpresaSoporte())
                .orElseThrow(() -> new RecursoNoEncontradoException("Asignación", idAsignacion));
        EmpresaSoporte empresa = empresaDAO.findById(usuario.idEmpresaSoporte()).orElseThrow();

        String numero = numeroDeActa(asignacion);
        byte[] pdf = generador.generar(datosDelActa(numero, asignacion, empresa));

        if (guardar) {
            documentoService.registrarGenerado(asignacion.getEquipo(), idAsignacion, TIPO_ACTA, numero + ".pdf", pdf,
                    "Acta generada por el sistema", usuario.idUsuario());
            log.info("Acta {} guardada como documento por el usuario {}", numero, usuario.idUsuario());
        }
        return new ActaPdf(numero, pdf);
    }

    /** AE-AAAA-NNNN: año de la asignación y su número, como en el prototipo (AE-2026-0007). */
    static String numeroDeActa(Asignacion asignacion) {
        int anio = asignacion.getFechaAsignacion().atZoneSameInstant(ZONA_LIMA).getYear();
        return "AE-%d-%04d".formatted(anio, asignacion.getIdAsignacion());
    }

    private DatosActa datosDelActa(String numero, Asignacion a, EmpresaSoporte empresa) {
        Equipo equipo = a.getEquipo();
        Modelo modelo = equipo.getModelo();
        String descripcionEquipo = modelo.getMarca().getNombre() + " " + modelo.getNombre()
                + " (" + modelo.getTipoEquipo().getNombre() + ")";
        return new DatosActa(
                numero,
                a.getFechaAsignacion(),
                a.getIdAsignacion(),
                empresa.getRazonSocial(),
                empresa.getRuc(),
                empresa.getEmailContacto(),
                a.getCliente().getRazonSocial(),
                a.getCliente().getRuc(),
                describir(a.getColaborador()),
                a.getColaborador() == null ? null : a.getColaborador().getNombreCompleto(),
                a.getUbicacion(),
                a.getTecnico().getNombreCompleto(),
                equipo.getCodigoActivo(),
                descripcionEquipo,
                equipo.getNumeroSerie(),
                equipo.getEspecificaciones(),
                a.getObservaciones(),
                qrService.imagen(equipo.getCodigoQr(), QrService.TAMANO_ETIQUETA));
    }

    private static String describir(Colaborador colaborador) {
        if (colaborador == null) {
            return null;
        }
        String texto = colaborador.getNombreCompleto() + " · DNI/CE " + colaborador.getNumeroDocumento();
        return colaborador.getCargo() == null ? texto : texto + " · " + colaborador.getCargo();
    }
}
