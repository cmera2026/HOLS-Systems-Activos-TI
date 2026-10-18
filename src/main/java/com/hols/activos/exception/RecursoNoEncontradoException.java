package com.hols.activos.exception;

import com.hols.activos.constant.CodigoError;
import org.springframework.http.HttpStatus;

/**
 * 404. También se usa cuando el recurso existe pero es de otra empresa:
 * así no se confirma que existe (RNF-S06).
 */
public class RecursoNoEncontradoException extends NegocioException {

    public RecursoNoEncontradoException(String recurso, Object id) {
        super(CodigoError.NO_ENCONTRADO, recurso + " " + id + " no encontrado.", null);
    }

    @Override
    public HttpStatus getStatus() {
        return HttpStatus.NOT_FOUND;
    }
}
