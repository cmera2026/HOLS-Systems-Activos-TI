package com.hols.activos.service;

import com.hols.activos.Datos;
import com.hols.activos.dao.InventarioEquipoDAO;
import com.hols.activos.dao.InventarioEquipoDAO.DisponibilidadFila;
import com.hols.activos.exception.ReglaNegocioException;
import com.hols.activos.model.dto.ReporteDTO.Disponibilidad;
import com.hols.activos.model.dto.ReporteDTO.DisponibilidadItem;
import com.hols.activos.model.dto.ReporteDTO.FiltroInventario;
import com.hols.activos.util.ExcelGenerator;
import com.hols.activos.util.ReportePdfGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReporteServiceTest {

    @Mock
    private InventarioEquipoDAO inventarioDAO;
    @Mock
    private ContextoOperacion contexto;

    private ReporteService service;

    @BeforeEach
    void preparar() {
        service = new ReporteService(inventarioDAO, new ExcelGenerator(), new ReportePdfGenerator(), contexto);
        lenient().when(contexto.empresa()).thenReturn(Datos.EMPRESA);
    }

    private static DisponibilidadFila fila(String estado, long cantidad) {
        return new DisponibilidadFila() {
            @Override
            public String getEstado() {
                return estado;
            }

            @Override
            public Long getCantidad() {
                return cantidad;
            }
        };
    }

    @Test
    void disponibilidadIncluyeLosCuatroEstadosAunqueEstenEnCero() {
        when(inventarioDAO.disponibilidad(Datos.EMPRESA))
                .thenReturn(List.of(fila("ASIGNADO", 5), fila("DISPONIBLE", 3)));

        Disponibilidad reporte = service.disponibilidad();

        assertEquals(8, reporte.total());
        assertEquals(List.of(
                new DisponibilidadItem("DISPONIBLE", 3),
                new DisponibilidadItem("ASIGNADO", 5),
                new DisponibilidadItem("EN_REPARACION", 0),
                new DisponibilidadItem("DESCARTADO", 0)), reporte.estados());
    }

    @Test
    void inventarioRechazaRangoInvertido() {
        FiltroInventario filtro = new FiltroInventario(null, null, null, null,
                LocalDate.of(2026, 9, 30), LocalDate.of(2026, 9, 1));

        assertThrows(ReglaNegocioException.class, () -> service.inventario(filtro));
    }

    @Test
    void inventarioRechazaEstadosInexistentes() {
        FiltroInventario filtro = new FiltroInventario(null, null, null, "PERDIDO", null, null);

        assertThrows(ReglaNegocioException.class, () -> service.inventario(filtro));
    }

    @Test
    void porTecnicoNoAceptaRangosDeMasDeUnAnio() {
        assertThrows(ReglaNegocioException.class,
                () -> service.porTecnico(LocalDate.of(2024, 1, 1), LocalDate.of(2026, 1, 1)));
    }
}
