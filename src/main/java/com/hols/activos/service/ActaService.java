package com.hols.activos.service;

import com.hols.activos.config.UsuarioActual;
import com.hols.activos.constant.EstadoEquipo;
import com.hols.activos.dao.AsignacionDAO;
import com.hols.activos.dao.EmpresaSoporteDAO;
import com.hols.activos.dao.UsuarioDAO;
import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.exception.ReglaNegocioException;
import com.hols.activos.model.Asignacion;
import com.hols.activos.model.Colaborador;
import com.hols.activos.model.EmpresaSoporte;
import com.hols.activos.model.Equipo;
import com.hols.activos.model.Modelo;
import com.hols.activos.model.Usuario;
import com.hols.activos.util.ActaPdfGenerator;
import com.hols.activos.util.ActaPdfGenerator.DatosActa;
import com.hols.activos.util.ActaPdfGenerator.DatosDevolucion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.util.Arrays;

/**
 * Actas de entrega (CU-08) y de devolución de una asignación. Se arman al vuelo
 * con los datos actuales; con guardar = true además quedan como documento del equipo.
 */
@Service
@Transactional
public class ActaService {

    private static final Logger log = LoggerFactory.getLogger(ActaService.class);
    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");
    private static final String TIPO_ENTREGA = "ACTA_ENTREGA";
    private static final String TIPO_DEVOLUCION = "ACTA_DEVOLUCION";

    public record ActaPdf(String numero, byte[] contenido) {

        // byte[] se compara por contenido, no por referencia (Sonar java:S6218)
        private Object[] campos() {
            return new Object[]{numero, contenido};
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof ActaPdf otro && Arrays.deepEquals(campos(), otro.campos());
        }

        @Override
        public int hashCode() {
            return Arrays.deepHashCode(campos());
        }

        @Override
        public String toString() {
            return "ActaPdf[" + numero + ", " + (contenido == null ? 0 : contenido.length) + " bytes]";
        }
    }

    private final AsignacionDAO asignacionDAO;
    private final EmpresaSoporteDAO empresaDAO;
    private final UsuarioDAO usuarioDAO;
    private final QrService qrService;
    private final ActaPdfGenerator generador;
    private final DocumentoService documentoService;
    private final ContextoOperacion contexto;

    public ActaService(AsignacionDAO asignacionDAO, EmpresaSoporteDAO empresaDAO, UsuarioDAO usuarioDAO,
                       QrService qrService, ActaPdfGenerator generador, DocumentoService documentoService,
                       ContextoOperacion contexto) {
        this.asignacionDAO = asignacionDAO;
        this.empresaDAO = empresaDAO;
        this.usuarioDAO = usuarioDAO;
        this.qrService = qrService;
        this.generador = generador;
        this.documentoService = documentoService;
        this.contexto = contexto;
    }

    /** Acta de entrega (CU-08). */
    public ActaPdf generar(Integer idAsignacion, boolean guardar) {
        return armar(idAsignacion, guardar, false);
    }

    /** Acta de devolución: solo existe cuando la asignación ya fue cerrada. */
    public ActaPdf generarDevolucion(Integer idAsignacion, boolean guardar) {
        return armar(idAsignacion, guardar, true);
    }

    private ActaPdf armar(Integer idAsignacion, boolean guardar, boolean devolucion) {
        UsuarioActual usuario = guardar ? contexto.paraEscritura() : contexto.usuario();
        Asignacion asignacion = asignacionDAO
                .findParaActaByIdAsignacionAndEquipoIdEmpresaSoporte(idAsignacion, usuario.idEmpresaSoporte())
                .orElseThrow(() -> new RecursoNoEncontradoException("Asignación", idAsignacion));
        if (devolucion && asignacion.estaAbierta()) {
            throw new ReglaNegocioException("La asignación " + idAsignacion + " todavía no tiene devolución.");
        }
        EmpresaSoporte empresa = empresaDAO.findById(usuario.idEmpresaSoporte()).orElseThrow();

        String numero = devolucion ? numeroDeDevolucion(asignacion) : numeroDeActa(asignacion);
        byte[] pdf = generador.generar(datosDelActa(numero, asignacion, empresa,
                devolucion ? datosDevolucion(asignacion) : null));

        if (guardar) {
            documentoService.registrarGenerado(asignacion.getEquipo(), idAsignacion,
                    devolucion ? TIPO_DEVOLUCION : TIPO_ENTREGA, numero + ".pdf", pdf,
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

    /** AD-AAAA-NNNN: misma numeración que la entrega, con el año de la devolución. */
    static String numeroDeDevolucion(Asignacion asignacion) {
        int anio = asignacion.getFechaDevolucion().atZoneSameInstant(ZONA_LIMA).getYear();
        return "AD-%d-%04d".formatted(anio, asignacion.getIdAsignacion());
    }

    private DatosDevolucion datosDevolucion(Asignacion a) {
        String recibidoPor = usuarioDAO.findById(a.getIdUsuarioDevolucion())
                .map(Usuario::getNombreCompleto)
                .orElse("—");
        String condicion = EstadoEquipo.desde(a.getEstadoDevolucion().getCodigo())
                .map(EstadoEquipo::texto)
                .orElse(a.getEstadoDevolucion().getCodigo());
        return new DatosDevolucion(a.getFechaDevolucion(), condicion, a.getObservacionesDevolucion(), recibidoPor);
    }

    private DatosActa datosDelActa(String numero, Asignacion a, EmpresaSoporte empresa, DatosDevolucion devolucion) {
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
                qrService.imagen(equipo.getCodigoQr(), QrService.TAMANO_ETIQUETA),
                devolucion);
    }

    private static String describir(Colaborador colaborador) {
        if (colaborador == null) {
            return null;
        }
        String texto = colaborador.getNombreCompleto() + " · DNI/CE " + colaborador.getNumeroDocumento();
        return colaborador.getCargo() == null ? texto : texto + " · " + colaborador.getCargo();
    }
}
