package com.hols.activos.service;

import com.hols.activos.constant.CodigoError;
import com.hols.activos.constant.EstadoEquipo;
import com.hols.activos.dao.AsignacionDAO;
import com.hols.activos.dao.DocumentoDAO;
import com.hols.activos.dao.EquipoDAO;
import com.hols.activos.dao.InventarioEquipoDAO;
import com.hols.activos.dao.MovimientoDAO;
import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.exception.ReglaNegocioException;
import com.hols.activos.model.Asignacion;
import com.hols.activos.model.Equipo;
import com.hols.activos.model.InventarioEquipo;
import com.hols.activos.model.dto.EquipoDTO.DocumentoItem;
import com.hols.activos.model.dto.EquipoDTO.Ficha;
import com.hols.activos.model.dto.EquipoDTO.MovimientoItem;
import com.hols.activos.model.dto.EquipoDTO.Resumen;
import com.hols.activos.model.dto.PaginaRespuesta;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.hols.activos.dao.Especificaciones.todos;
import static com.hols.activos.dao.InventarioEquipoFiltros.conEstado;
import static com.hols.activos.dao.InventarioEquipoFiltros.contiene;
import static com.hols.activos.dao.InventarioEquipoFiltros.deEmpresa;
import static com.hols.activos.dao.InventarioEquipoFiltros.dePropietario;
import static com.hols.activos.dao.InventarioEquipoFiltros.deTipo;

/**
 * Lecturas de equipos: buscador, ficha, ficha por QR, historial y documentos.
 * Separado de {@link EquipoService} para que las consultas no carguen con las
 * dependencias de escritura.
 */
@Service
@Transactional(readOnly = true)
public class EquipoConsultaService {

    public static final int POR_PAGINA = 50;
    private static final String RECURSO = "Equipo";

    private final InventarioEquipoDAO inventarioDAO;
    private final EquipoDAO equipoDAO;
    private final MovimientoDAO movimientoDAO;
    private final DocumentoDAO documentoDAO;
    private final AsignacionDAO asignacionDAO;
    private final ContextoOperacion contexto;

    public EquipoConsultaService(InventarioEquipoDAO inventarioDAO, EquipoDAO equipoDAO,
                                 MovimientoDAO movimientoDAO, DocumentoDAO documentoDAO,
                                 AsignacionDAO asignacionDAO, ContextoOperacion contexto) {
        this.inventarioDAO = inventarioDAO;
        this.equipoDAO = equipoDAO;
        this.movimientoDAO = movimientoDAO;
        this.documentoDAO = documentoDAO;
        this.asignacionDAO = asignacionDAO;
        this.contexto = contexto;
    }

    public PaginaRespuesta<Resumen> buscar(String texto, String estado, Short idTipo, Integer idCliente, int pagina) {
        Specification<InventarioEquipo> filtro = todos(
                deEmpresa(contexto.empresa()),
                contiene(texto),
                conEstado(codigoDeEstado(estado)),
                deTipo(idTipo),
                dePropietario(idCliente));
        PageRequest solicitud = PageRequest.of(Math.max(pagina, 1) - 1, POR_PAGINA, Sort.by("codigoActivo"));
        return PaginaRespuesta.de(inventarioDAO.findAll(filtro, solicitud), Resumen::desde);
    }

    public Ficha ficha(Integer idEquipo) {
        Integer empresa = contexto.empresa();
        InventarioEquipo vista = inventarioDAO.findByIdEquipoAndIdEmpresaSoporte(idEquipo, empresa)
                .orElseThrow(() -> new RecursoNoEncontradoException(RECURSO, idEquipo));
        return Ficha.desde(vista, equipoPropio(idEquipo, empresa));
    }

    /** CU-03: el QR lleva un UUID, no el id, para que no se pueda adivinar otro equipo. */
    public Ficha fichaPorQr(UUID codigoQr) {
        Integer empresa = contexto.empresa();
        InventarioEquipo vista = inventarioDAO.findByCodigoQrAndIdEmpresaSoporte(codigoQr, empresa)
                .orElseThrow(() -> new RecursoNoEncontradoException(RECURSO, "con QR " + codigoQr));
        return Ficha.desde(vista, equipoPropio(vista.getIdEquipo(), empresa));
    }

    public List<MovimientoItem> historial(Integer idEquipo) {
        equipoPropio(idEquipo, contexto.empresa());
        return movimientoDAO.findByIdEquipoOrderByFechaDescIdMovimientoDesc(idEquipo).stream()
                .map(MovimientoItem::desde)
                .toList();
    }

    public List<DocumentoItem> documentos(Integer idEquipo) {
        equipoPropio(idEquipo, contexto.empresa());
        return documentoDAO.findByEquipoIdEquipoOrderByCreatedAtDesc(idEquipo).stream()
                .map(DocumentoItem::desde)
                .toList();
    }

    /**
     * Búsqueda exacta para "Escanear QR" cuando la etiqueta no se lee: acepta el
     * código de activo (EQ-000001, o solo 1) o el número de serie.
     */
    public Optional<Integer> idPorCodigoOSerie(String texto) {
        String limpio = texto == null ? "" : texto.trim();
        if (limpio.isEmpty()) {
            return Optional.empty();
        }
        Integer empresa = contexto.empresa();
        return inventarioDAO.findFirstByIdEmpresaSoporteAndCodigoActivoIgnoreCase(empresa, codigoActivo(limpio))
                .or(() -> inventarioDAO.findFirstByIdEmpresaSoporteAndNumeroSerieIgnoreCase(empresa, limpio))
                .map(InventarioEquipo::getIdEquipo);
    }

    /** "15" o "000015" se completan a EQ-000015, igual que lo arma el trigger de la BD. */
    static String codigoActivo(String texto) {
        if (texto.matches("\\d{1,6}")) {
            return "EQ-%06d".formatted(Integer.parseInt(texto));
        }
        return texto;
    }

    /** Id de la asignación abierta, para enlazar el acta desde la ficha. */
    public Optional<Integer> asignacionAbierta(Integer idEquipo) {
        equipoPropio(idEquipo, contexto.empresa());
        return asignacionDAO.findFirstByEquipoIdEquipoAndFechaDevolucionIsNull(idEquipo)
                .map(Asignacion::getIdAsignacion);
    }

    private Equipo equipoPropio(Integer idEquipo, Integer empresa) {
        return equipoDAO.findByIdEquipoAndIdEmpresaSoporte(idEquipo, empresa)
                .orElseThrow(() -> new RecursoNoEncontradoException(RECURSO, idEquipo));
    }

    private static String codigoDeEstado(String estado) {
        if (estado == null || estado.isBlank()) {
            return null;
        }
        return EstadoEquipo.desde(estado)
                .map(Enum::name)
                .orElseThrow(() -> new ReglaNegocioException(CodigoError.DATOS_INVALIDOS,
                        "Estado '" + estado + "' no existe."));
    }
}
