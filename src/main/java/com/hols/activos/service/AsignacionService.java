package com.hols.activos.service;

import com.hols.activos.config.UsuarioActual;
import com.hols.activos.constant.ApiRutas;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.constant.EstadoEquipo;
import com.hols.activos.constant.RolCodigo;
import com.hols.activos.dao.AsignacionDAO;
import com.hols.activos.dao.ColaboradorDAO;
import com.hols.activos.dao.EmpresaClienteDAO;
import com.hols.activos.dao.EquipoDAO;
import com.hols.activos.dao.UsuarioDAO;
import com.hols.activos.exception.ConflictoException;
import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.exception.ReglaNegocioException;
import com.hols.activos.model.Asignacion;
import com.hols.activos.model.Colaborador;
import com.hols.activos.model.EmpresaCliente;
import com.hols.activos.model.Equipo;
import com.hols.activos.model.Usuario;
import com.hols.activos.model.dto.AsignacionDTO.Creada;
import com.hols.activos.model.dto.AsignacionDTO.Devolucion;
import com.hols.activos.model.dto.AsignacionDTO.Devuelta;
import com.hols.activos.model.dto.AsignacionDTO.Item;
import com.hols.activos.model.dto.AsignacionDTO.Registro;
import com.hols.activos.util.Textos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

import static com.hols.activos.dao.Especificaciones.todos;

/**
 * Asignación (CU-07) y devolución (CU-09) de equipos.
 * <p>
 * El cambio de estado del equipo y el registro en movimientos los hacen los
 * triggers de asignaciones; aquí solo se guarda la fila.
 */
@Service
@Transactional
public class AsignacionService {

    private static final Logger log = LoggerFactory.getLogger(AsignacionService.class);
    private static final String RECURSO = "Asignación";

    private final AsignacionDAO asignacionDAO;
    private final EquipoDAO equipoDAO;
    private final EmpresaClienteDAO clienteDAO;
    private final ColaboradorDAO colaboradorDAO;
    private final UsuarioDAO usuarioDAO;
    private final CatalogoService catalogo;
    private final ContextoOperacion contexto;

    public AsignacionService(AsignacionDAO asignacionDAO, EquipoDAO equipoDAO, EmpresaClienteDAO clienteDAO,
                             ColaboradorDAO colaboradorDAO, UsuarioDAO usuarioDAO, CatalogoService catalogo,
                             ContextoOperacion contexto) {
        this.asignacionDAO = asignacionDAO;
        this.equipoDAO = equipoDAO;
        this.clienteDAO = clienteDAO;
        this.colaboradorDAO = colaboradorDAO;
        this.usuarioDAO = usuarioDAO;
        this.catalogo = catalogo;
        this.contexto = contexto;
    }

    public Creada asignar(Registro datos) {
        UsuarioActual usuario = contexto.paraEscritura();
        Integer empresa = usuario.idEmpresaSoporte();

        Equipo equipo = equipoDAO.findByIdEquipoAndIdEmpresaSoporte(datos.idEquipo(), empresa)
                .orElseThrow(() -> new RecursoNoEncontradoException("Equipo", datos.idEquipo()));
        validarDisponible(equipo);

        EmpresaCliente cliente = clienteDAO.findByIdClienteAndIdEmpresaSoporte(datos.idCliente(), empresa)
                .orElseThrow(() -> new ReglaNegocioException("El cliente " + datos.idCliente() + " no existe."));
        if (!cliente.isActivo()) {
            throw new ReglaNegocioException("El cliente " + cliente.getRazonSocial() + " está inactivo.");
        }

        Asignacion asignacion = new Asignacion();
        asignacion.setEquipo(equipo);
        asignacion.setCliente(cliente);
        asignacion.setColaborador(colaboradorDelCliente(datos.idColaborador(), cliente));
        asignacion.setTecnico(tecnicoPropio(datos.idTecnico(), empresa));
        asignacion.setIdUsuarioRegistro(usuario.idUsuario());
        asignacion.setFechaAsignacion(fechaAsignacion(datos.fechaAsignacion()));
        asignacion.setUbicacion(Textos.limpio(datos.ubicacion()));
        asignacion.setObservaciones(Textos.limpio(datos.observaciones()));

        Asignacion guardada = asignacionDAO.saveAndFlush(asignacion);
        log.info("Equipo {} asignado al cliente {} (asignación {}, usuario {})",
                equipo.getCodigoActivo(), cliente.getIdCliente(), guardada.getIdAsignacion(), usuario.idUsuario());
        return new Creada(guardada.getIdAsignacion(), EstadoEquipo.ASIGNADO.name(),
                ApiRutas.ASIGNACIONES + "/" + guardada.getIdAsignacion() + "/acta.pdf");
    }

    public Devuelta devolver(Integer idAsignacion, Devolucion datos) {
        EstadoEquipo condicion = EstadoEquipo.desde(datos.condicion())
                .filter(EstadoEquipo::esValidoParaDevolucion)
                .orElseThrow(() -> new ReglaNegocioException(CodigoError.DATOS_INVALIDOS,
                        "Condición inválida. Use DISPONIBLE, EN_REPARACION o DESCARTADO."));

        UsuarioActual usuario = contexto.paraEscritura();
        Asignacion asignacion = asignacionDAO
                .findConDetalleByIdAsignacionAndEquipoIdEmpresaSoporte(idAsignacion, usuario.idEmpresaSoporte())
                .orElseThrow(() -> new RecursoNoEncontradoException(RECURSO, idAsignacion));
        if (!asignacion.estaAbierta()) {
            throw new ReglaNegocioException("La asignación " + idAsignacion + " ya fue cerrada.");
        }

        asignacion.setFechaDevolucion(OffsetDateTime.now());
        asignacion.setEstadoDevolucion(catalogo.estado(condicion));
        asignacion.setIdUsuarioDevolucion(usuario.idUsuario());
        asignacion.setObservacionesDevolucion(Textos.limpio(datos.observaciones()));
        asignacionDAO.saveAndFlush(asignacion);

        log.info("Devolución de la asignación {}: equipo {} queda {} (usuario {})",
                idAsignacion, asignacion.getEquipo().getCodigoActivo(), condicion, usuario.idUsuario());
        return new Devuelta(idAsignacion, condicion.name(), asignacion.getFechaDevolucion());
    }

    @Transactional(readOnly = true)
    public List<Item> listar(Boolean activa, Integer idCliente, Integer idTecnico) {
        Specification<Asignacion> filtro = todos(
                deEmpresa(contexto.empresa()),
                activa == null ? null : abiertas(activa),
                idCliente == null ? null : (root, q, cb) -> cb.equal(root.get("cliente").get("idCliente"), idCliente),
                idTecnico == null ? null : (root, q, cb) -> cb.equal(root.get("tecnico").get("idUsuario"), idTecnico));
        return asignacionDAO.findAll(filtro, Sort.by(Sort.Direction.DESC, "fechaAsignacion")).stream()
                .map(Item::desde)
                .toList();
    }

    @Transactional(readOnly = true)
    public Item obtener(Integer idAsignacion) {
        return asignacionDAO
                .findConDetalleByIdAsignacionAndEquipoIdEmpresaSoporte(idAsignacion, contexto.empresa())
                .map(Item::desde)
                .orElseThrow(() -> new RecursoNoEncontradoException(RECURSO, idAsignacion));
    }

    private void validarDisponible(Equipo equipo) {
        if (!equipo.getEstado().es(EstadoEquipo.DISPONIBLE)
                || asignacionDAO.existsByEquipoIdEquipoAndFechaDevolucionIsNull(equipo.getIdEquipo())) {
            throw new ConflictoException(CodigoError.EQUIPO_NO_DISPONIBLE,
                    "El equipo " + equipo.getCodigoActivo() + " no está DISPONIBLE (estado actual: "
                            + equipo.getEstado().getCodigo() + ").");
        }
    }

    private Colaborador colaboradorDelCliente(Integer idColaborador, EmpresaCliente cliente) {
        if (idColaborador == null) {
            return null;
        }
        Colaborador colaborador = colaboradorDAO
                .findByIdColaboradorAndClienteIdCliente(idColaborador, cliente.getIdCliente())
                .orElseThrow(() -> new ReglaNegocioException("El colaborador " + idColaborador
                        + " no pertenece al cliente " + cliente.getRazonSocial() + "."));
        if (!colaborador.isActivo()) {
            throw new ReglaNegocioException("El colaborador " + colaborador.getNombreCompleto() + " está inactivo.");
        }
        return colaborador;
    }

    private Usuario tecnicoPropio(Integer idTecnico, Integer empresa) {
        Usuario tecnico = usuarioDAO.findByIdUsuarioAndIdEmpresaSoporte(idTecnico, empresa)
                .orElseThrow(() -> new ReglaNegocioException("El técnico " + idTecnico + " no existe."));
        if (!RolCodigo.TECNICO.name().equals(tecnico.getRol().getCodigo()) || !tecnico.isActivo()) {
            throw new ReglaNegocioException(tecnico.getNombreCompleto() + " no es un técnico activo.");
        }
        return tecnico;
    }

    private static OffsetDateTime fechaAsignacion(OffsetDateTime solicitada) {
        OffsetDateTime ahora = OffsetDateTime.now();
        if (solicitada == null) {
            return ahora;
        }
        // Se tolera un pequeño desfase de reloj entre el celular del técnico y el servidor
        if (solicitada.isAfter(ahora.plusMinutes(5))) {
            throw new ReglaNegocioException("La fecha de asignación no puede ser futura.");
        }
        return solicitada;
    }

    private static Specification<Asignacion> deEmpresa(Integer empresa) {
        return (root, query, cb) -> cb.equal(root.get("equipo").get("idEmpresaSoporte"), empresa);
    }

    private static Specification<Asignacion> abiertas(boolean activa) {
        return (root, query, cb) -> activa
                ? cb.isNull(root.get("fechaDevolucion"))
                : cb.isNotNull(root.get("fechaDevolucion"));
    }
}
