package com.hols.activos.exception;

import org.springframework.http.HttpStatus;

/** 401 en el login. El mensaje es el mismo si falla el correo o la contraseña. */
public class CredencialesInvalidasException extends NegocioException {

    public CredencialesInvalidasException(String codigo, String mensaje) {
        super(codigo, mensaje, null);
    }

    @Override
    public HttpStatus getStatus() {
        return HttpStatus.UNAUTHORIZED;
    }
}
