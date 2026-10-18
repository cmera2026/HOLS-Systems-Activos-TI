package com.hols.activos.model.dto;

import com.fasterxml.jackson.annotation.JsonRawValue;
import com.hols.activos.model.Auditoria;

import java.time.OffsetDateTime;
import java.util.List;

public final class AuditoriaDTO {

    private AuditoriaDTO() {
    }

    /** Una fila del detalle: el valor de un campo antes y después de la operación. */
    public record Cambio(String campo, String antes, String despues, boolean cambio) {
    }

    public record Detalle(Item registro, List<Cambio> cambios) {
    }

    /** "antes" y "despues" ya son JSON (JSONB de la BD): se envían tal cual. */
    public record Item(
            Long idAuditoria,
            OffsetDateTime fecha,
            String usuario,
            String accion,
            String tabla,
            Long idRegistro,
            String ip,
            @JsonRawValue String antes,
            @JsonRawValue String despues) {

        public static Item desde(Auditoria a) {
            return new Item(a.getIdAuditoria(), a.getFecha(),
                    a.getUsuario() == null ? null : a.getUsuario().getNombreCompleto(),
                    a.getAccion(), a.getTablaAfectada(), a.getIdRegistro(), a.getIpOrigen(),
                    a.getDatosAnteriores(), a.getDatosNuevos());
        }
    }
}
