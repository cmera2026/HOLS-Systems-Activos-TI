package com.hols.activos.exception;

import com.hols.activos.constant.CodigoError;
import org.springframework.http.HttpStatus;

/** 422: los datos están bien formados pero una regla de negocio lo impide. */
public class ReglaNegocioException extends NegocioException {

    public ReglaNegocioException(String mensaje) {
        this(CodigoError.REGLA_NEGOCIO, mensaje);
    }

    public ReglaNegocioException(String codigo, String mensaje) {
        super(codigo, mensaje, null);
    }

    @Override
    public HttpStatus getStatus() {
        return HttpStatus.UNPROCESSABLE_CONTENT;
    }
}
