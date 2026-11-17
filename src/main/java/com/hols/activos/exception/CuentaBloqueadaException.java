package com.hols.activos.exception;

import org.springframework.http.HttpStatus;

import java.util.Map;

/** 429 en el login: demasiados intentos fallidos con ese correo (ver IntentosLoginService). */
public class CuentaBloqueadaException extends NegocioException {

    public CuentaBloqueadaException(String codigo, String mensaje, long minutosRestantes) {
        super(codigo, mensaje, Map.of("minutos_restantes", minutosRestantes));
    }

    @Override
    public HttpStatus getStatus() {
        return HttpStatus.TOO_MANY_REQUESTS;
    }
}
