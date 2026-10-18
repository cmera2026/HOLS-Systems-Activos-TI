package com.hols.activos.model.dto;

import java.util.Map;

/**
 * Formato único de error de la API:
 * <pre>{ "error": { "codigo": "...", "mensaje": "...", "detalle": {...} } }</pre>
 */
public record ErrorRespuesta(Cuerpo error) {

    public record Cuerpo(String codigo, String mensaje, Map<String, Object> detalle) {
    }

    public static ErrorRespuesta de(String codigo, String mensaje) {
        return new ErrorRespuesta(new Cuerpo(codigo, mensaje, null));
    }

    public static ErrorRespuesta de(String codigo, String mensaje, Map<String, Object> detalle) {
        return new ErrorRespuesta(new Cuerpo(codigo, mensaje, detalle));
    }
}
