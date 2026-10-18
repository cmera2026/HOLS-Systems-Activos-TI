package com.hols.activos.model.dto;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/** Respuesta paginada. "pagina" empieza en 1, como la ve el usuario. */
public record PaginaRespuesta<T>(long total, int pagina, int porPagina, List<T> datos) {

    public static <E, T> PaginaRespuesta<T> de(Page<E> pagina, Function<E, T> mapeo) {
        return new PaginaRespuesta<>(
                pagina.getTotalElements(),
                pagina.getNumber() + 1,
                pagina.getSize(),
                pagina.getContent().stream().map(mapeo).toList());
    }
}
