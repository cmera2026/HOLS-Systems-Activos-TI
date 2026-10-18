package com.hols.activos.model.dto;

import com.hols.activos.model.Asignacion;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

public final class AsignacionDTO {

    private AsignacionDTO() {
    }

    /** POST /asignaciones. El coordinador que registra sale del token. */
    public record Registro(
            @NotNull Integer idEquipo,
            @NotNull Integer idCliente,
            Integer idColaborador,
            @NotNull Integer idTecnico,
            OffsetDateTime fechaAsignacion,
            @Size(max = 150) String ubicacion,
            @Size(max = 2000) String observaciones) {
    }

    /** PATCH /asignaciones/{id}/devolucion. condicion: DISPONIBLE, EN_REPARACION o DESCARTADO. */
    public record Devolucion(
            @NotBlank String condicion,
            @Size(max = 2000) String observaciones) {
    }

    public record Creada(Integer idAsignacion, String estadoEquipo, String actaUrl) {
    }

    public record Devuelta(Integer idAsignacion, String estadoEquipo, OffsetDateTime fechaDevolucion) {
    }

    public record Item(
            Integer idAsignacion,
            Integer idEquipo,
            String codigoActivo,
            String modelo,
            Integer idCliente,
            String cliente,
            String colaborador,
            String tecnico,
            OffsetDateTime fechaAsignacion,
            String ubicacion,
            String observaciones,
            boolean activa,
            OffsetDateTime fechaDevolucion,
            String condicionDevolucion,
            String observacionesDevolucion) {

        public static Item desde(Asignacion a) {
            return new Item(
                    a.getIdAsignacion(),
                    a.getEquipo().getIdEquipo(),
                    a.getEquipo().getCodigoActivo(),
                    a.getEquipo().getModelo().getNombre(),
                    a.getCliente().getIdCliente(),
                    a.getCliente().getRazonSocial(),
                    a.getColaborador() == null ? null : a.getColaborador().getNombreCompleto(),
                    a.getTecnico().getNombreCompleto(),
                    a.getFechaAsignacion(),
                    a.getUbicacion(),
                    a.getObservaciones(),
                    a.estaAbierta(),
                    a.getFechaDevolucion(),
                    a.getEstadoDevolucion() == null ? null : a.getEstadoDevolucion().getCodigo(),
                    a.getObservacionesDevolucion());
        }
    }
}
