package com.hols.activos.util;

import org.apache.commons.lang3.StringUtils;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Limpieza de lo que escribe el usuario antes de guardarlo.
 */
public final class Textos {

    // Todo lo que acepta cumple también el CHECK de email de HS_BD_01_esquema.sql.
    // Cuantificadores posesivos (++) y partes del dominio sin punto: tiempo lineal,
    // sin backtracking que un texto largo pueda explotar (ReDoS, Sonar java:S8786).
    private static final Pattern EMAIL_BD = Pattern.compile("^[^@\\s]++@[^@\\s.]++(?:\\.[^@\\s.]++)++$");

    private Textos() {
    }

    /** Quita espacios en los extremos; si queda vacío devuelve null. */
    public static String limpio(String valor) {
        return StringUtils.trimToNull(valor);
    }

    /** Para nombres y razones sociales: además junta espacios repetidos. */
    public static String nombre(String valor) {
        return StringUtils.trimToNull(StringUtils.normalizeSpace(valor));
    }

    public static String email(String valor) {
        String limpio = StringUtils.trimToNull(valor);
        return limpio == null ? null : limpio.toLowerCase(Locale.ROOT);
    }

    /**
     * Mismo criterio que el CHECK de la BD: exige dominio con punto.
     * El @Email de Bean Validation acepta "a@b", la BD no.
     */
    public static boolean emailValido(String email) {
        return email != null && EMAIL_BD.matcher(email).matches();
    }

    /** Escapa los comodines de LIKE para que el usuario no pueda usarlos. */
    public static String patronContiene(String texto) {
        String escapado = texto.toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escapado + "%";
    }
}
