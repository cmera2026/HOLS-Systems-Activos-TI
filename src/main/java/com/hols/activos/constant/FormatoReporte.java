package com.hols.activos.constant;

import com.hols.activos.exception.ReglaNegocioException;

public enum FormatoReporte {
    JSON,
    XLSX,
    PDF;

    public static FormatoReporte desde(String valor) {
        if (valor == null || valor.isBlank()) {
            return JSON;
        }
        try {
            return valueOf(valor.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ReglaNegocioException(CodigoError.FORMATO_NO_SOPORTADO,
                    "Formato '" + valor + "' no soportado. Use json, xlsx o pdf.");
        }
    }
}
