package com.hols.activos.util;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Contenido de un reporte (Excel o PDF): título, filtros usados, columnas, filas y
 * una fila opcional de totales (docs/REPORTES.md, sección Exportación).
 */
public record TablaReporte(
        String titulo,
        Map<String, String> filtros,
        List<String> columnas,
        List<List<Object>> filas,
        List<Object> totales) {

    public TablaReporte {
        Preconditions.checkArgument(titulo != null && !titulo.isBlank(), "El reporte necesita un título");
        Preconditions.checkArgument(columnas != null && !columnas.isEmpty(), "El reporte necesita columnas");
        filtros = filtros == null ? ImmutableMap.of() : ImmutableMap.copyOf(filtros);
        columnas = ImmutableList.copyOf(columnas);
        filas = filas == null ? List.of() : List.copyOf(filas);
        // los totales pueden tener celdas vacías (null), por eso no se usa List.copyOf
        totales = totales == null ? List.of() : Collections.unmodifiableList(new ArrayList<>(totales));
    }
}
