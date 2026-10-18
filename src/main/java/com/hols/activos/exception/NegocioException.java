package com.hols.activos.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.util.Map;

/**
 * Base de los errores que el sistema lanza a propósito. Cada subclase
 * define el status HTTP; el código lo usa el frontend para reaccionar.
 */
@Getter
public abstract class NegocioException extends RuntimeException {

    private final String codigo;
    private final transient Map<String, Object> detalle;

    protected NegocioException(String codigo, String mensaje, Map<String, Object> detalle) {
        super(mensaje);
        this.codigo = codigo;
        this.detalle = detalle;
    }

    public abstract HttpStatus getStatus();
}
