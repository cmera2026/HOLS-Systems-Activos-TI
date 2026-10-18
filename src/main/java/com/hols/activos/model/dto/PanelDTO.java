package com.hols.activos.model.dto;

import com.hols.activos.dao.MovimientoDAO.MovimientoReciente;
import com.hols.activos.model.InventarioEquipo;
import com.hols.activos.model.dto.ReporteDTO.Disponibilidad;
import com.hols.activos.model.dto.ReporteDTO.PorCliente;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** Todo lo que muestra la pantalla Panel (CU-13) en una sola consulta del controller. */
public record PanelDTO(
        Disponibilidad disponibilidad,
        List<PorCliente> porCliente,
        long maximoPorCliente,
        List<Movimiento> recientes,
        List<GarantiaVencida> garantiasVencidas) {

    public long cantidad(String estado) {
        return disponibilidad.estados().stream()
                .filter(e -> e.estado().equals(estado))
                .mapToLong(ReporteDTO.DisponibilidadItem::cantidad)
                .findFirst()
                .orElse(0);
    }

    /** Ancho de la barra de "Equipos por cliente" respecto al cliente con más equipos. */
    public long porcentaje(long valor) {
        return maximoPorCliente == 0 ? 0 : Math.round(valor * 100.0 / maximoPorCliente);
    }

    public record Movimiento(Integer idEquipo, String codigoActivo, String modelo, String tipo, String estadoNuevo,
                             String observacion, OffsetDateTime fecha) {

        public static Movimiento desde(MovimientoReciente m) {
            return new Movimiento(m.getIdEquipo(), m.getCodigoActivo(), m.getModelo(), m.getTipo(),
                    m.getEstadoNuevo(), m.getObservacion(), m.getFecha());
        }
    }

    public record GarantiaVencida(Integer idEquipo, String codigoActivo, String modelo, LocalDate fechaFin) {

        public static GarantiaVencida desde(InventarioEquipo v) {
            return new GarantiaVencida(v.getIdEquipo(), v.getCodigoActivo(), v.getModelo(), v.getFechaFinGarantia());
        }
    }
}
