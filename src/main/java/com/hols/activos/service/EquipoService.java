package com.hols.activos.service;

import com.hols.activos.config.UsuarioActual;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.constant.EstadoEquipo;
import com.hols.activos.dao.EmpresaClienteDAO;
import com.hols.activos.dao.EquipoDAO;
import com.hols.activos.dao.ModeloDAO;
import com.hols.activos.exception.ConflictoException;
import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.exception.ReglaNegocioException;
import com.hols.activos.model.EmpresaCliente;
import com.hols.activos.model.Equipo;
import com.hols.activos.model.Modelo;
import com.hols.activos.model.dto.EquipoDTO.CambioEstado;
import com.hols.activos.model.dto.EquipoDTO.Creado;
import com.hols.activos.model.dto.EquipoDTO.Edicion;
import com.hols.activos.model.dto.EquipoDTO.EstadoActual;
import com.hols.activos.model.dto.EquipoDTO.Registro;
import com.hols.activos.util.Textos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Registro, edición y cambio de estado de equipos (SS-01).
 * <p>
 * La BD vuelve a validar casi todo con triggers; aquí se valida antes para
 * devolver mensajes claros y no depender del texto de una excepción SQL.
 */
@Service
@Transactional
public class EquipoService {

    private static final Logger log = LoggerFactory.getLogger(EquipoService.class);
    private static final String RECURSO = "Equipo";
    public static final int STOCK_PROPIO = 0;

    private final EquipoDAO equipoDAO;
    private final ModeloDAO modeloDAO;
    private final EmpresaClienteDAO clienteDAO;
    private final CatalogoService catalogo;
    private final ContextoOperacion contexto;

    public EquipoService(EquipoDAO equipoDAO, ModeloDAO modeloDAO, EmpresaClienteDAO clienteDAO,
                         CatalogoService catalogo, ContextoOperacion contexto) {
        this.equipoDAO = equipoDAO;
        this.modeloDAO = modeloDAO;
        this.clienteDAO = clienteDAO;
        this.catalogo = catalogo;
        this.contexto = contexto;
    }

    /** CU-01. El código EQ-000001 lo genera la BD; el UUID del QR se genera aquí. */
    public Creado registrar(Registro datos) {
        UsuarioActual usuario = contexto.paraEscritura();
        Integer empresa = usuario.idEmpresaSoporte();

        Modelo modelo = modeloDAO.buscarConDetalle(datos.idModelo())
                .orElseThrow(() -> new ReglaNegocioException("El modelo " + datos.idModelo() + " no existe."));
        String serie = Textos.limpio(datos.numeroSerie());
        validarSerie(serie, modelo, empresa);
        validarFechas(datos.fechaCompra(), datos.fechaFinGarantia());

        Equipo equipo = new Equipo();
        equipo.setIdEmpresaSoporte(empresa);
        equipo.setModelo(modelo);
        equipo.setEstado(catalogo.estado(EstadoEquipo.DISPONIBLE));
        equipo.setNumeroSerie(serie);
        equipo.setCodigoQr(UUID.randomUUID());
        equipo.setClientePropietario(clientePropio(datos.idClientePropietario(), empresa));
        equipo.setEspecificaciones(Textos.limpio(datos.especificaciones()));
        equipo.setFechaCompra(datos.fechaCompra());
        equipo.setCostoCompra(datos.costoCompra());
        equipo.setFechaFinGarantia(datos.fechaFinGarantia());
        equipo.setObservaciones(Textos.limpio(datos.observaciones()));
        equipo.setIdUsuarioRegistro(usuario.idUsuario());

        Equipo guardado = equipoDAO.saveAndFlush(equipo);
        log.info("Equipo {} registrado (id {}) por el usuario {}",
                guardado.getCodigoActivo(), guardado.getIdEquipo(), usuario.idUsuario());
        return Creado.desde(guardado);
    }

    /** Edita datos descriptivos. El estado no se toca aquí: va por {@link #cambiarEstado}. */
    public void editar(Integer idEquipo, Edicion datos) {
        UsuarioActual usuario = contexto.paraEscritura();
        Equipo equipo = equipoPropio(idEquipo, usuario.idEmpresaSoporte());

        if (datos.idClientePropietario() != null) {
            // 0 = vuelve al stock propio de la empresa de soporte
            equipo.setClientePropietario(datos.idClientePropietario() == STOCK_PROPIO ? null
                    : clientePropio(datos.idClientePropietario(), usuario.idEmpresaSoporte()));
        }
        if (datos.especificaciones() != null) {
            equipo.setEspecificaciones(Textos.limpio(datos.especificaciones()));
        }
        if (datos.fechaCompra() != null) {
            equipo.setFechaCompra(datos.fechaCompra());
        }
        if (datos.costoCompra() != null) {
            equipo.setCostoCompra(datos.costoCompra());
        }
        if (datos.fechaFinGarantia() != null) {
            equipo.setFechaFinGarantia(datos.fechaFinGarantia());
        }
        if (datos.observaciones() != null) {
            equipo.setObservaciones(Textos.limpio(datos.observaciones()));
        }
        validarFechas(equipo.getFechaCompra(), equipo.getFechaFinGarantia());

        equipoDAO.saveAndFlush(equipo);
        log.info("Equipo {} editado por el usuario {}", idEquipo, usuario.idUsuario());
    }

    /** CU-10. Pasa por fn_cambiar_estado_equipo para que quede en el historial. */
    public EstadoActual cambiarEstado(Integer idEquipo, CambioEstado datos) {
        EstadoEquipo nuevo = EstadoEquipo.desde(datos.estado())
                .orElseThrow(() -> new ReglaNegocioException(CodigoError.DATOS_INVALIDOS,
                        "Estado '" + datos.estado() + "' no existe."));
        if (nuevo == EstadoEquipo.ASIGNADO) {
            throw new ReglaNegocioException("Para asignar un equipo registre una asignación.");
        }

        UsuarioActual usuario = contexto.paraEscritura();
        Equipo equipo = equipoPropio(idEquipo, usuario.idEmpresaSoporte());
        if (equipo.getEstado().es(EstadoEquipo.ASIGNADO)) {
            throw new ReglaNegocioException("El equipo está ASIGNADO; primero registre la devolución.");
        }
        if (equipo.getEstado().es(EstadoEquipo.DESCARTADO)) {
            throw new ReglaNegocioException("El equipo ya fue DESCARTADO; su estado es final.");
        }

        equipoDAO.cambiarEstado(idEquipo, nuevo.name(), usuario.idUsuario(), Textos.limpio(datos.observacion()));
        log.info("Equipo {} pasa de {} a {} (usuario {})",
                idEquipo, equipo.getEstado().getCodigo(), nuevo, usuario.idUsuario());
        return new EstadoActual(idEquipo, nuevo.name());
    }

    private Equipo equipoPropio(Integer idEquipo, Integer empresa) {
        return equipoDAO.findByIdEquipoAndIdEmpresaSoporte(idEquipo, empresa)
                .orElseThrow(() -> new RecursoNoEncontradoException(RECURSO, idEquipo));
    }

    private EmpresaCliente clientePropio(Integer idCliente, Integer empresa) {
        if (idCliente == null) {
            return null;
        }
        return clienteDAO.findByIdClienteAndIdEmpresaSoporte(idCliente, empresa)
                .orElseThrow(() -> new ReglaNegocioException("El cliente propietario " + idCliente + " no existe."));
    }

    private void validarSerie(String serie, Modelo modelo, Integer empresa) {
        if (serie == null) {
            if (modelo.getTipoEquipo().isRequiereSerie()) {
                throw new ReglaNegocioException("Un equipo de tipo " + modelo.getTipoEquipo().getNombre()
                        + " requiere número de serie.");
            }
            return;
        }
        equipoDAO.findFirstByIdEmpresaSoporteAndNumeroSerie(empresa, serie).ifPresent(existente -> {
            throw new ConflictoException(CodigoError.SERIE_DUPLICADA,
                    "Esa serie ya está registrada como " + existente.getCodigoActivo() + ".", "numero_serie");
        });
    }

    private static void validarFechas(LocalDate compra, LocalDate finGarantia) {
        if (compra != null && compra.isAfter(LocalDate.now())) {
            throw new ReglaNegocioException("La fecha de compra no puede ser futura.");
        }
        if (compra != null && finGarantia != null && finGarantia.isBefore(compra)) {
            throw new ReglaNegocioException("La garantía no puede terminar antes de la fecha de compra.");
        }
    }
}
