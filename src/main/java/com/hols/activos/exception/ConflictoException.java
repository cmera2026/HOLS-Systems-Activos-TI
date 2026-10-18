package com.hols.activos.exception;

import org.springframework.http.HttpStatus;

import java.util.Map;

/** 409: duplicados o un estado que no permite la operación. */
public class ConflictoException extends NegocioException {

    public ConflictoException(String codigo, String mensaje) {
        super(codigo, mensaje, null);
    }

    public ConflictoException(String codigo, String mensaje, String campo) {
        super(codigo, mensaje, Map.of("campo", campo));
    }

    @Override
    public HttpStatus getStatus() {
        return HttpStatus.CONFLICT;
    }
}
