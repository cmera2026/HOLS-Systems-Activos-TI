package com.hols.activos.service;

import com.hols.activos.Datos;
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
import com.hols.activos.model.Equipo;
import com.hols.activos.model.dto.AsignacionDTO.Creada;
import com.hols.activos.model.dto.AsignacionDTO.Devolucion;
import com.hols.activos.model.dto.AsignacionDTO.Devuelta;
import com.hols.activos.model.dto.AsignacionDTO.Registro;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AsignacionServiceTest {

    @Mock
    private AsignacionDAO asignacionDAO;
    @Mock
    private EquipoDAO equipoDAO;
    @Mock
    private EmpresaClienteDAO clienteDAO;
    @Mock
    private ColaboradorDAO colaboradorDAO;
    @Mock
    private UsuarioDAO usuarioDAO;
    @Mock
    private CatalogoService catalogo;
    @Mock
    private ContextoOperacion contexto;

    private AsignacionService service;

    @BeforeEach
    void preparar() {
        service = new AsignacionService(asignacionDAO, equipoDAO, clienteDAO, colaboradorDAO, usuarioDAO,
                catalogo, contexto);
        lenient().when(contexto.paraEscritura()).thenReturn(Datos.coordinador());
    }

    @Nested
    class Asignar {

        private final Registro datos = new Registro(2, 1, null, Datos.TECNICO, null, " Almacén Callao ", null);

        @Test
        void registraLaAsignacionConElCoordinadorDelToken() {
            Equipo equipo = Datos.equipo(2, EstadoEquipo.DISPONIBLE);
            when(equipoDAO.findByIdEquipoAndIdEmpresaSoporte(2, Datos.EMPRESA)).thenReturn(Optional.of(equipo));
            when(clienteDAO.findByIdClienteAndIdEmpresaSoporte(1, Datos.EMPRESA)).thenReturn(Optional.of(Datos.cliente(1)));
            when(usuarioDAO.findByIdUsuarioAndIdEmpresaSoporte(Datos.TECNICO, Datos.EMPRESA))
                    .thenReturn(Optional.of(Datos.usuario(Datos.TECNICO, RolCodigo.TECNICO)));
            when(asignacionDAO.saveAndFlush(any(Asignacion.class))).thenAnswer(inv -> {
                Asignacion a = inv.getArgument(0);
                a.setIdAsignacion(7);
                return a;
            });

            Creada creada = service.asignar(datos);

            ArgumentCaptor<Asignacion> guardada = ArgumentCaptor.forClass(Asignacion.class);
            verify(asignacionDAO).saveAndFlush(guardada.capture());
            assertEquals(Datos.COORDINADOR, guardada.getValue().getIdUsuarioRegistro());
            assertEquals("Almacén Callao", guardada.getValue().getUbicacion());
            assertNotNull(guardada.getValue().getFechaAsignacion());

            assertEquals(7, creada.idAsignacion());
            assertEquals("ASIGNADO", creada.estadoEquipo());
            assertEquals("/api/v1/asignaciones/7/acta.pdf", creada.actaUrl());
        }

        @Test
        @DisplayName("No debe asignar un equipo que está en reparación")
        void soloSeAsignanEquiposDisponibles() {
            // GIVEN: el DAO simulado devuelve un equipo EN_REPARACION
            when(equipoDAO.findByIdEquipoAndIdEmpresaSoporte(2, Datos.EMPRESA))
                    .thenReturn(Optional.of(Datos.equipo(2, EstadoEquipo.EN_REPARACION)));

            // WHEN: se intenta asignar
            ConflictoException error = assertThrows(ConflictoException.class, () -> service.asignar(datos));

            // THEN: se rechaza y la asignación nunca se guarda
            assertEquals(CodigoError.EQUIPO_NO_DISPONIBLE, error.getCodigo());
            verify(asignacionDAO, never()).saveAndFlush(any());
        }

        @Test
        void unEquipoDeOtraEmpresaNoExiste() {
            when(equipoDAO.findByIdEquipoAndIdEmpresaSoporte(2, Datos.EMPRESA)).thenReturn(Optional.empty());

            assertThrows(RecursoNoEncontradoException.class, () -> service.asignar(datos));
        }

        @Test
        void elColaboradorDebeSerDelCliente() {
            when(equipoDAO.findByIdEquipoAndIdEmpresaSoporte(2, Datos.EMPRESA))
                    .thenReturn(Optional.of(Datos.equipo(2, EstadoEquipo.DISPONIBLE)));
            when(clienteDAO.findByIdClienteAndIdEmpresaSoporte(1, Datos.EMPRESA)).thenReturn(Optional.of(Datos.cliente(1)));
            when(colaboradorDAO.findByIdColaboradorAndClienteIdCliente(9, 1)).thenReturn(Optional.empty());
            Registro conColaborador = new Registro(2, 1, 9, Datos.TECNICO, null, null, null);

            assertThrows(ReglaNegocioException.class, () -> service.asignar(conColaborador));
            verify(asignacionDAO, never()).saveAndFlush(any());
        }

        @Test
        void elResponsableDebeTenerRolTecnico() {
            when(equipoDAO.findByIdEquipoAndIdEmpresaSoporte(2, Datos.EMPRESA))
                    .thenReturn(Optional.of(Datos.equipo(2, EstadoEquipo.DISPONIBLE)));
            when(clienteDAO.findByIdClienteAndIdEmpresaSoporte(1, Datos.EMPRESA)).thenReturn(Optional.of(Datos.cliente(1)));
            when(usuarioDAO.findByIdUsuarioAndIdEmpresaSoporte(Datos.TECNICO, Datos.EMPRESA))
                    .thenReturn(Optional.of(Datos.usuario(Datos.TECNICO, RolCodigo.GERENTE)));

            assertThrows(ReglaNegocioException.class, () -> service.asignar(datos));
        }

        @Test
        void noAceptaFechasFuturas() {
            when(equipoDAO.findByIdEquipoAndIdEmpresaSoporte(2, Datos.EMPRESA))
                    .thenReturn(Optional.of(Datos.equipo(2, EstadoEquipo.DISPONIBLE)));
            when(clienteDAO.findByIdClienteAndIdEmpresaSoporte(1, Datos.EMPRESA)).thenReturn(Optional.of(Datos.cliente(1)));
            when(usuarioDAO.findByIdUsuarioAndIdEmpresaSoporte(Datos.TECNICO, Datos.EMPRESA))
                    .thenReturn(Optional.of(Datos.usuario(Datos.TECNICO, RolCodigo.TECNICO)));
            Registro futura = new Registro(2, 1, null, Datos.TECNICO, OffsetDateTime.now().plusDays(2), null, null);

            assertThrows(ReglaNegocioException.class, () -> service.asignar(futura));
        }
    }

    @Nested
    class Devolver {

        private Asignacion abierta() {
            Asignacion a = new Asignacion();
            a.setIdAsignacion(3);
            a.setEquipo(Datos.equipo(2, EstadoEquipo.ASIGNADO));
            a.setCliente(Datos.cliente(1));
            a.setFechaAsignacion(OffsetDateTime.now().minusDays(10));
            return a;
        }

        @Test
        void cierraLaAsignacionConLaCondicionIndicada() {
            Asignacion asignacion = abierta();
            when(asignacionDAO.findConDetalleByIdAsignacionAndEquipoIdEmpresaSoporte(3, Datos.EMPRESA))
                    .thenReturn(Optional.of(asignacion));
            when(catalogo.estado(EstadoEquipo.EN_REPARACION)).thenReturn(Datos.estado(EstadoEquipo.EN_REPARACION));

            Devuelta devuelta = service.devolver(3, new Devolucion("EN_REPARACION", "Pantalla rota"));

            assertNotNull(asignacion.getFechaDevolucion());
            assertEquals("EN_REPARACION", asignacion.getEstadoDevolucion().getCodigo());
            assertEquals(Datos.COORDINADOR, asignacion.getIdUsuarioDevolucion());
            assertEquals("Pantalla rota", asignacion.getObservacionesDevolucion());
            assertEquals("EN_REPARACION", devuelta.estadoEquipo());
            verify(asignacionDAO).saveAndFlush(asignacion);
        }

        @Test
        void noSePuedeDevolverDosVeces() {
            Asignacion cerrada = abierta();
            cerrada.setFechaDevolucion(OffsetDateTime.now().minusDays(1));
            when(asignacionDAO.findConDetalleByIdAsignacionAndEquipoIdEmpresaSoporte(3, Datos.EMPRESA))
                    .thenReturn(Optional.of(cerrada));

            assertThrows(ReglaNegocioException.class, () -> service.devolver(3, new Devolucion("DISPONIBLE", null)));
            verify(asignacionDAO, never()).saveAndFlush(any());
        }

        @Test
        void asignadoNoEsUnaCondicionDeDevolucion() {
            ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
                    () -> service.devolver(3, new Devolucion("ASIGNADO", null)));

            assertEquals(CodigoError.DATOS_INVALIDOS, error.getCodigo());
        }

        @Test
        void unaAsignacionDeOtraEmpresaNoExiste() {
            when(asignacionDAO.findConDetalleByIdAsignacionAndEquipoIdEmpresaSoporte(3, Datos.EMPRESA))
                    .thenReturn(Optional.empty());

            assertThrows(RecursoNoEncontradoException.class,
                    () -> service.devolver(3, new Devolucion("DISPONIBLE", null)));
        }
    }
}
