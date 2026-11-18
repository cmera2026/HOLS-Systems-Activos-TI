package com.hols.activos.util;

import org.apache.commons.lang3.StringUtils;

import java.util.Locale;
import java.util.Set;

/**
 * Reglas de una contraseña nueva (OWASP A07: fallas de identificación).
 * La usan la pantalla de usuarios y la API, así que no se puede saltar
 * creando el usuario por otro lado.
 */
public final class PoliticaPassword {

    public static final int MINIMO = 8;
    /** BCrypt solo toma los primeros 72 bytes. */
    public static final int MAXIMO = 72;

    public static final String AYUDA = "Mínimo " + MINIMO + " caracteres, con mayúscula, minúscula, número y símbolo.";

    // Las primeras que prueba cualquier ataque de diccionario
    private static final Set<String> COMUNES = Set.of(
            "password", "contraseña", "contrasena", "qwerty", "12345678", "123456789", "admin123",
            "bienvenido", "iloveyou", "abc12345");

    private PoliticaPassword() {
    }

    /**
     * @return el motivo por el que no sirve, o null si la contraseña cumple.
     */
    public static String problema(String password, String email) {
        if (StringUtils.isBlank(password) || password.length() < MINIMO) {
            return "Mínimo " + MINIMO + " caracteres.";
        }
        if (password.length() > MAXIMO) {
            return "Máximo " + MAXIMO + " caracteres.";
        }
        if (password.chars().noneMatch(Character::isUpperCase)) {
            return "Debe tener al menos una mayúscula.";
        }
        if (password.chars().noneMatch(Character::isLowerCase)) {
            return "Debe tener al menos una minúscula.";
        }
        if (password.chars().noneMatch(Character::isDigit)) {
            return "Debe tener al menos un número.";
        }
        if (password.chars().allMatch(Character::isLetterOrDigit)) {
            return "Debe tener al menos un símbolo (por ejemplo * # ! @).";
        }
        String minuscula = password.toLowerCase(Locale.ROOT);
        String sinAdornos = minuscula.replaceAll("[^\\p{L}]", "");
        if (COMUNES.contains(minuscula.replaceAll("[^\\p{L}\\p{N}]", "")) || COMUNES.contains(sinAdornos)) {
            return "Es una contraseña muy común; elija otra.";
        }
        String usuario = StringUtils.substringBefore(StringUtils.defaultString(email), "@").toLowerCase(Locale.ROOT);
        if (usuario.length() >= 3 && minuscula.contains(usuario)) {
            return "No debe contener el nombre de usuario del correo.";
        }
        return null;
    }

    public static boolean cumple(String password, String email) {
        return problema(password, email) == null;
    }
}
