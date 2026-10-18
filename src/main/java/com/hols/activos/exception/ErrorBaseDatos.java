package com.hols.activos.exception;

import com.google.common.base.Throwables;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;

import java.util.Optional;

/**
 * Lo que interesa de un error de PostgreSQL: el SQLSTATE y el mensaje limpio.
 * Los triggers lanzan RAISE EXCEPTION (P0001) con mensajes pensados para el
 * usuario, así que esos se pueden mostrar tal cual.
 */
public record ErrorBaseDatos(String sqlState, String mensaje, String restriccion) {

    public static final String UNICO = "23505";
    public static final String LLAVE_FORANEA = "23503";
    public static final String CHECK = "23514";
    public static final String NO_NULO = "23502";
    public static final String TRIGGER = "P0001";

    public static Optional<ErrorBaseDatos> desde(Throwable error) {
        return Throwables.getCausalChain(error).stream()
                .filter(PSQLException.class::isInstance)
                .map(PSQLException.class::cast)
                .findFirst()
                .map(ErrorBaseDatos::de);
    }

    private static ErrorBaseDatos de(PSQLException e) {
        ServerErrorMessage servidor = e.getServerErrorMessage();
        String mensaje = servidor != null ? servidor.getMessage() : e.getMessage();
        String restriccion = servidor != null ? servidor.getConstraint() : null;
        return new ErrorBaseDatos(e.getSQLState(), mensaje, restriccion);
    }

    public boolean es(String estado) {
        return estado.equals(sqlState);
    }
}
