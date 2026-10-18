package com.hols.activos.dao;

import org.springframework.data.jpa.domain.Specification;

import java.util.Arrays;
import java.util.Objects;

public final class Especificaciones {

    private Especificaciones() {
    }

    /**
     * Combina con AND el filtro obligatorio (normalmente el tenant) y los
     * opcionales que sí vinieron; los nulos se ignoran.
     */
    @SafeVarargs
    public static <T> Specification<T> todos(Specification<T> obligatorio, Specification<T>... opcionales) {
        return Arrays.stream(opcionales)
                .filter(Objects::nonNull)
                .reduce(obligatorio, Specification::and);
    }
}
