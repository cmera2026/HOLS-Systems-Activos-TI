package com.hols.activos.model.dto;

import com.hols.activos.dao.InventarioEquipoDAO.DisponibilidadFila;
import com.hols.activos.dao.InventarioEquipoDAO.EntregaTecnicoFila;
import com.hols.activos.dao.InventarioEquipoDAO.FacturacionFila;
import com.hols.activos.dao.InventarioEquipoDAO.ResumenClienteFila;
import com.hols.activos.model.InventarioEquipo;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

public final class ReporteDTO {

    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");

    private ReporteDTO() {
    }

    /** Filtros opcionales del reporte de inventario (CU-12). */
    public record FiltroInventario(
            Integer idCliente,
            Short idTipo,
            String categoria,
            String estado,
            LocalDate desde,
            LocalDate hasta) {
    }

    public record Inventario(int total,Map<String, Long> totalesPorEstado, List<InventarioFila> datos) {
    }

    public record InventarioFila(
            String codigoActivo,
            String numeroSerie,
            String tipoEquipo,
            String categoriaEquipo,
            String marca,
            String modelo,
            String estado,
            String clientePropietario,
            String clienteAsignado,
            String colaboradorAsignado,
            String tecnicoResponsable,
            String ubicacion,
            OffsetDateTime fechaAsignacion,
            LocalDate fechaFinGarantia,
            Boolean garantiaVigente) {

        public static InventarioFila desde(InventarioEquipo v) {
            return new InventarioFila(v.getCodigoActivo(), v.getNumeroSerie(), v.getTipoEquipo(),
                    v.getCategoriaEquipo(), v.getMarca(), v.getModelo(), v.getEstado(),
                    v.getClientePropietario(), v.getClienteAsignado(), v.getColaboradorAsignado(),
                    v.getTecnicoResponsable(), v.getUbicacion(), v.getFechaAsignacion(),
                    v.getFechaFinGarantia(), v.getGarantiaVigente());
        }
    }

    public record Disponibilidad(long total, List<DisponibilidadItem> estados) {
    }

    public record Facturacion(String plan, BigDecimal precioPorEquipo, long equiposFacturables,
                              BigDecimal montoMensual) {

        public static Facturacion desde(FacturacionFila f) {
            return new Facturacion(f.getPlan(), f.getPrecioPorEquipo(), f.getEquiposFacturables(),
                    f.getMontoMensual());
        }
    }

    public record DisponibilidadItem(String estado, long cantidad) {

        public static DisponibilidadItem desde(DisponibilidadFila f) {
            return new DisponibilidadItem(f.getEstado(), f.getCantidad());
        }
    }

    public record PorCliente(
            String cliente,
            long total,
            long asignados,
            long disponibles,
            long enReparacion,
            long descartados) {

        public static PorCliente desde(ResumenClienteFila f) {
            return new PorCliente(f.getCliente(), f.getTotal(), f.getAsignados(), f.getDisponibles(),
                    f.getEnReparacion(), f.getDescartados());
        }
    }

    public record PorTecnico(
            String tecnico,
            String codigoActivo,
            String modelo,
            String cliente,
            OffsetDateTime fechaAsignacion,
            OffsetDateTime fechaDevolucion,
            String condicionDevolucion) {

        public static PorTecnico desde(EntregaTecnicoFila f) {
            return new PorTecnico(f.getTecnico(), f.getCodigoActivo(), f.getModelo(), f.getCliente(),
                    enLima(f.getFechaAsignacion()), enLima(f.getFechaDevolucion()), f.getCondicionDevolucion());
        }

        private static OffsetDateTime enLima(Instant instante) {
            return instante == null ? null : instante.atZone(ZONA_LIMA).toOffsetDateTime();
        }
    }
}
