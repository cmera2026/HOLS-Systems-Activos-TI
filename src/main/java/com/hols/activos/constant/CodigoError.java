package com.hols.activos.constant;

/**
 * Códigos que viajan en el campo "error.codigo" de la respuesta.
 * El frontend se guía por estos, no por el texto del mensaje.
 */
public final class CodigoError {

    public static final String DATOS_INVALIDOS = "DATOS_INVALIDOS";
    public static final String NO_ENCONTRADO = "NO_ENCONTRADO";
    public static final String NO_AUTENTICADO = "NO_AUTENTICADO";
    public static final String CREDENCIALES_INVALIDAS = "CREDENCIALES_INVALIDAS";
    public static final String USUARIO_INACTIVO = "USUARIO_INACTIVO";
    public static final String CUENTA_BLOQUEADA = "CUENTA_BLOQUEADA";
    public static final String SIN_PERMISO = "SIN_PERMISO";
    public static final String DUPLICADO = "DUPLICADO";
    public static final String SERIE_DUPLICADA = "SERIE_DUPLICADA";
    public static final String RUC_DUPLICADO = "RUC_DUPLICADO";
    public static final String EMAIL_DUPLICADO = "EMAIL_DUPLICADO";
    public static final String DOCUMENTO_DUPLICADO = "DOCUMENTO_DUPLICADO";
    public static final String EQUIPO_NO_DISPONIBLE = "EQUIPO_NO_DISPONIBLE";
    public static final String REGISTRO_EN_USO = "REGISTRO_EN_USO";
    public static final String PASSWORD_DEBIL = "PASSWORD_DEBIL";
    public static final String REGLA_NEGOCIO = "REGLA_NEGOCIO";
    public static final String FORMATO_NO_SOPORTADO = "FORMATO_NO_SOPORTADO";
    public static final String ERROR_INTERNO = "ERROR_INTERNO";

    private CodigoError() {
    }
}
