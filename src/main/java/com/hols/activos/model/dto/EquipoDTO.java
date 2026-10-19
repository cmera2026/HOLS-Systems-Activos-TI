package com.hols.activos.model.dto;

import com.hols.activos.model.Documento;
import com.hols.activos.model.Equipo;
import com.hols.activos.model.InventarioEquipo;
import com.hols.activos.model.Movimiento;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public final class EquipoDTO {

    private EquipoDTO() {
    }

    /** POST /equipos. El código EQ, el QR y el estado los pone el sistema. */
    public record Registro(
            @NotNull Integer idModelo,
            @Size(max = 60) String numeroSerie,
            Integer idClientePropietario,
            @Size(max = 2000) String especificaciones,
            LocalDate fechaCompra,
            @PositiveOrZero @Digits(integer = 8, fraction = 2) BigDecimal costoCompra,
            LocalDate fechaFinGarantia,
            @Size(max = 2000) String observaciones) {
    }

    /**
     * PATCH /equipos/{id}. Solo se actualizan los campos que llegan.
     * id_cliente_propietario = 0 devuelve el equipo al stock propio.
     */
    public record Edicion(
            Integer idClientePropietario,
            @Size(max = 2000) String especificaciones,
            LocalDate fechaCompra,
            @PositiveOrZero @Digits(integer = 8, fraction = 2) BigDecimal costoCompra,
            LocalDate fechaFinGarantia,
            @Size(max = 2000) String observaciones) {
    }

    public record CambioEstado(
            @NotBlank String estado,
            @Size(max = 500) String observacion) {
    }

    public record Creado(Integer idEquipo, String codigoActivo, UUID codigoQr, String estado) {

        public static Creado desde(Equipo equipo) {
            return new Creado(equipo.getIdEquipo(), equipo.getCodigoActivo(), equipo.getCodigoQr(),
                    equipo.getEstado().getCodigo());
        }
    }

    public record EstadoActual(Integer idEquipo, String estado) {
    }

    /** Fila del buscador (CU-02). */
    public record Resumen(
            Integer idEquipo,
            String codigoActivo,
            String numeroSerie,
            String tipoEquipo,
            String marca,
            String modelo,
            String estado,
            String clientePropietario,
            String clienteAsignado,
            String colaboradorAsignado,
            Boolean garantiaVigente) {

        public static Resumen desde(InventarioEquipo v) {
            return new Resumen(v.getIdEquipo(), v.getCodigoActivo(), v.getNumeroSerie(), v.getTipoEquipo(),
                    v.getMarca(), v.getModelo(), v.getEstado(), v.getClientePropietario(),
                    v.getClienteAsignado(), v.getColaboradorAsignado(), v.getGarantiaVigente());
        }
    }

    /** Ficha completa (CU-03), también la que se abre al escanear el QR. */
    public record Ficha(
            Integer idEquipo,
            String codigoActivo,
            UUID codigoQr,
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
            String especificaciones,
            LocalDate fechaCompra,
            BigDecimal costoCompra,
            LocalDate fechaFinGarantia,
            Boolean garantiaVigente,
            String observaciones,
            Integer idClientePropietario) {

        public static Ficha desde(InventarioEquipo v, Equipo e) {
            return new Ficha(v.getIdEquipo(), v.getCodigoActivo(), v.getCodigoQr(), v.getNumeroSerie(),
                    v.getTipoEquipo(), v.getCategoriaEquipo(), v.getMarca(), v.getModelo(), v.getEstado(),
                    v.getClientePropietario(), v.getClienteAsignado(), v.getColaboradorAsignado(),
                    v.getTecnicoResponsable(), v.getUbicacion(), v.getFechaAsignacion(),
                    e.getEspecificaciones(), e.getFechaCompra(), e.getCostoCompra(), v.getFechaFinGarantia(),
                    v.getGarantiaVigente(), e.getObservaciones(),
                    e.getClientePropietario() == null ? null : e.getClientePropietario().getIdCliente());
        }
    }

    public record MovimientoItem(
            OffsetDateTime fecha,
            String tipo,
            String estadoAnterior,
            String estadoNuevo,
            String usuario,
            String observacion) {

        public static MovimientoItem desde(Movimiento m) {
            return new MovimientoItem(m.getFecha(), m.getTipoMovimiento(),
                    m.getEstadoAnterior() == null ? null : m.getEstadoAnterior().getCodigo(),
                    m.getEstadoNuevo().getCodigo(),
                    m.getUsuario().getNombreCompleto(),
                    m.getObservacion());
        }
    }

    public record DocumentoItem(
            Integer idDocumento,
            String tipo,
            String nombreArchivo,
            String tipoMime,
            Integer tamanoBytes,
            Integer idAsignacion,
            String descripcion,
            OffsetDateTime fecha) {

        public static DocumentoItem desde(Documento d) {
            return new DocumentoItem(d.getIdDocumento(), d.getTipoDocumento().getCodigo(), d.getNombreArchivo(),
                    d.getTipoMime(), d.getTamanoBytes(), d.getIdAsignacion(), d.getDescripcion(), d.getCreatedAt());
        }
    }
}
