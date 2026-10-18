package com.hols.activos.constant;

import java.util.Arrays;
import java.util.Optional;

/**
 * Códigos de la tabla estados_equipo. El CHECK de la BD solo admite estos cuatro.
 */
public enum EstadoEquipo {
    DISPONIBLE("Disponible"),
    ASIGNADO("Asignado"),
    EN_REPARACION("En reparación"),
    DESCARTADO("Descartado");

    private final String texto;

    EstadoEquipo(String texto) {
        this.texto = texto;
    }

    /** Cómo se muestra en pantalla. */
    public String texto() {
        return texto;
    }

    public static Optional<EstadoEquipo> desde(String codigo) {
        if (codigo == null) {
            return Optional.empty();
        }
        String normalizado = codigo.trim().toUpperCase();
        return Arrays.stream(values())
                .filter(e -> e.name().equals(normalizado))
                .findFirst();
    }

    /** Estados en los que puede quedar un equipo al ser devuelto (RRN-06). */
    public boolean esValidoParaDevolucion() {
        return this != ASIGNADO;
    }
}
