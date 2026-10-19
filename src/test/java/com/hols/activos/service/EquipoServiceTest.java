package com.hols.activos.service;

import com.hols.activos.Datos;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.constant.EstadoEquipo;
import com.hols.activos.dao.EmpresaClienteDAO;
import com.hols.activos.dao.EquipoDAO;
import com.hols.activos.dao.ModeloDAO;
import com.hols.activos.exception.ConflictoException;
import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.exception.ReglaNegocioException;
import com.hols.activos.model.Equipo;
import com.hols.activos.model.dto.EquipoDTO.CambioEstado;
import com.hols.activos.model.dto.EquipoDTO.Creado;
import com.hols.activos.model.dto.EquipoDTO.Edicion;
import com.hols.activos.model.dto.EquipoDTO.EstadoActual;
import com.hols.activos.model.dto.EquipoDTO.Registro;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EquipoServiceTest {

    @Mock
    private EquipoDAO equipoDAO;
    @Mock
    private ModeloDAO modeloDAO;
    @Mock
    private EmpresaClienteDAO clienteDAO;
    @Mock
    private CatalogoService catalogo;
    @Mock
    private ContextoOperacion contexto;

    private EquipoService service;

    @BeforeEach
    void preparar() {
        service = new EquipoService(equipoDAO, modeloDAO, clienteDAO, catalogo, contexto);
        lenient().when(contexto.paraEscritura()).thenReturn(Datos.coordinador());
        lenient().when(catalogo.estado(EstadoEquipo.DISPONIBLE)).thenReturn(Datos.estado(EstadoEquipo.DISPONIBLE));
    }

    private static Registro registro(String serie, Integer idCliente) {
        return new Registro(1, serie, idCliente, "i5-1335U, 16 GB", LocalDate.of(2026, 9, 25),
                new BigDecimal("3899.90"), LocalDate.of(2029, 9, 25), null);
    }

    @Nested
    class Registrar {

        @Test
        void guardaElEquipoDisponibleEnLaEmpresaDelToken() {
            when(modeloDAO.buscarConDetalle(1)).thenReturn(Optional.of(Datos.modelo(true)));
            when(equipoDAO.findFirstByIdEmpresaSoporteAndNumeroSerie(Datos.EMPRESA, "DL5440-0011"))
                    .thenReturn(Optional.empty());
            when(equipoDAO.saveAndFlush(any(Equipo.class))).thenAnswer(inv -> {
                Equipo e = inv.getArgument(0);
                e.setIdEquipo(11);
                e.setCodigoActivo("EQ-000011");
                return e;
            });

            Creado creado = service.registrar(registro("  DL5440-0011 ", null));

            ArgumentCaptor<Equipo> guardado = ArgumentCaptor.forClass(Equipo.class);
            verify(equipoDAO).saveAndFlush(guardado.capture());
            Equipo e = guardado.getValue();
            assertEquals(Datos.EMPRESA, e.getIdEmpresaSoporte());
            assertEquals(Datos.COORDINADOR, e.getIdUsuarioRegistro());
            assertEquals("DL5440-0011", e.getNumeroSerie());
            assertNotNull(e.getCodigoQr());
            assertNull(e.getClientePropietario());

            assertEquals(11, creado.idEquipo());
            assertEquals("EQ-000011", creado.codigoActivo());
            assertEquals("DISPONIBLE", creado.estado());
        }

        @Test
        void exigeSerieSiElTipoLaRequiere() {
            when(modeloDAO.buscarConDetalle(1)).thenReturn(Optional.of(Datos.modelo(true)));

            assertThrows(ReglaNegocioException.class, () -> service.registrar(registro("   ", null)));
            verify(equipoDAO, never()).saveAndFlush(any());
        }

        @Test
        void permiteAccesoriosSinSerie() {
            when(modeloDAO.buscarConDetalle(1)).thenReturn(Optional.of(Datos.modelo(false)));
            when(equipoDAO.saveAndFlush(any(Equipo.class))).thenAnswer(inv -> inv.getArgument(0));

            service.registrar(registro(null, null));

            verify(equipoDAO).saveAndFlush(any(Equipo.class));
            verify(equipoDAO, never()).findFirstByIdEmpresaSoporteAndNumeroSerie(anyInt(), anyString());
        }

        @Test
        void rechazaSerieRepetidaIndicandoElCodigoExistente() {
            when(modeloDAO.buscarConDetalle(1)).thenReturn(Optional.of(Datos.modelo(true)));
            when(equipoDAO.findFirstByIdEmpresaSoporteAndNumeroSerie(Datos.EMPRESA, "DL5440-0001"))
                    .thenReturn(Optional.of(Datos.equipo(1, EstadoEquipo.ASIGNADO)));

            ConflictoException error = assertThrows(ConflictoException.class,
                    () -> service.registrar(registro("DL5440-0001", null)));

            assertEquals(CodigoError.SERIE_DUPLICADA, error.getCodigo());
            assertEquals("Esa serie ya está registrada como EQ-000001.", error.getMessage());
            verify(equipoDAO, never()).saveAndFlush(any());
        }

        @Test
        void rechazaClientePropietarioDeOtraEmpresa() {
            when(modeloDAO.buscarConDetalle(1)).thenReturn(Optional.of(Datos.modelo(true)));
            when(equipoDAO.findFirstByIdEmpresaSoporteAndNumeroSerie(any(), any())).thenReturn(Optional.empty());
            when(clienteDAO.findByIdClienteAndIdEmpresaSoporte(99, Datos.EMPRESA)).thenReturn(Optional.empty());

            assertThrows(ReglaNegocioException.class, () -> service.registrar(registro("X-1", 99)));
            verify(equipoDAO, never()).saveAndFlush(any());
        }

        @Test
        void rechazaGarantiaAnteriorALaCompra() {
            when(modeloDAO.buscarConDetalle(1)).thenReturn(Optional.of(Datos.modelo(true)));
            when(equipoDAO.findFirstByIdEmpresaSoporteAndNumeroSerie(any(), any())).thenReturn(Optional.empty());
            Registro datos = new Registro(1, "X-1", null, null, LocalDate.of(2026, 1, 10), null,
                    LocalDate.of(2025, 1, 10), null);

            assertThrows(ReglaNegocioException.class, () -> service.registrar(datos));
        }

        @Test
        void rechazaModeloInexistente() {
            when(modeloDAO.buscarConDetalle(1)).thenReturn(Optional.empty());

            assertThrows(ReglaNegocioException.class, () -> service.registrar(registro("X-1", null)));
        }
    }

    @Nested
    class CambiarEstado {

        @Test
        void usaLaFuncionDeLaBdParaQueQuedeEnElHistorial() {
            when(equipoDAO.findByIdEquipoAndIdEmpresaSoporte(5, Datos.EMPRESA))
                    .thenReturn(Optional.of(Datos.equipo(5, EstadoEquipo.DISPONIBLE)));

            EstadoActual resultado = service.cambiarEstado(5, new CambioEstado("en_reparacion", " Teclado dañado "));

            verify(equipoDAO).cambiarEstado(5, "EN_REPARACION", Datos.COORDINADOR, "Teclado dañado");
            assertEquals("EN_REPARACION", resultado.estado());
        }

        @Test
        void noPermitePasarAAsignadoManualmente() {
            assertThrows(ReglaNegocioException.class,
                    () -> service.cambiarEstado(5, new CambioEstado("ASIGNADO", null)));
            verify(equipoDAO, never()).cambiarEstado(any(), any(), any(), any());
        }

        @Test
        void unEquipoAsignadoPrimeroDebeDevolverse() {
            when(equipoDAO.findByIdEquipoAndIdEmpresaSoporte(5, Datos.EMPRESA))
                    .thenReturn(Optional.of(Datos.equipo(5, EstadoEquipo.ASIGNADO)));

            assertThrows(ReglaNegocioException.class,
                    () -> service.cambiarEstado(5, new CambioEstado("EN_REPARACION", null)));
        }

        @Test
        void descartadoEsUnEstadoFinal() {
            when(equipoDAO.findByIdEquipoAndIdEmpresaSoporte(5, Datos.EMPRESA))
                    .thenReturn(Optional.of(Datos.equipo(5, EstadoEquipo.DESCARTADO)));

            assertThrows(ReglaNegocioException.class,
                    () -> service.cambiarEstado(5, new CambioEstado("DISPONIBLE", null)));
        }

        @Test
        void rechazaEstadosQueNoExisten() {
            ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
                    () -> service.cambiarEstado(5, new CambioEstado("PRESTADO", null)));
            assertEquals(CodigoError.DATOS_INVALIDOS, error.getCodigo());
        }
    }

    @Nested
    class Editar {

        @Test
        void unEquipoDeOtraEmpresaNoExiste() {
            when(equipoDAO.findByIdEquipoAndIdEmpresaSoporte(7, Datos.EMPRESA)).thenReturn(Optional.empty());

            assertThrows(RecursoNoEncontradoException.class,
                    () -> service.editar(7, new Edicion(null, "nuevo", null, null, null, null)));
        }

        @Test
        void propietarioCeroDevuelveElEquipoAlStockPropio() {
            Equipo equipo = Datos.equipo(7, EstadoEquipo.DISPONIBLE);
            equipo.setClientePropietario(Datos.cliente(1));
            when(equipoDAO.findByIdEquipoAndIdEmpresaSoporte(7, Datos.EMPRESA)).thenReturn(Optional.of(equipo));

            service.editar(7, new Edicion(EquipoService.STOCK_PROPIO, null, null, null, null, null));

            assertNull(equipo.getClientePropietario());
            verify(clienteDAO, never()).findByIdClienteAndIdEmpresaSoporte(any(), any());
        }

        @Test
        void soloCambiaLosCamposEnviados() {
            Equipo equipo = Datos.equipo(7, EstadoEquipo.DISPONIBLE);
            equipo.setEspecificaciones("8 GB");
            equipo.setCostoCompra(new BigDecimal("100.00"));
            when(equipoDAO.findByIdEquipoAndIdEmpresaSoporte(7, Datos.EMPRESA)).thenReturn(Optional.of(equipo));

            service.editar(7, new Edicion(null, "16 GB", null, null, null, null));

            assertEquals("16 GB", equipo.getEspecificaciones());
            assertEquals(new BigDecimal("100.00"), equipo.getCostoCompra());
            verify(equipoDAO).saveAndFlush(equipo);
        }
    }
}
