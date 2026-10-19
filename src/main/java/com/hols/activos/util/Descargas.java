package com.hols.activos.util;

import com.hols.activos.constant.FormatoReporte;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.time.ZoneId;

/** Arma la respuesta de descarga de un reporte (la usan la API y las páginas web). */
public final class Descargas {

    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");

    private Descargas() {
    }

    public static ResponseEntity<byte[]> reporte(String nombreBase, FormatoReporte formato, byte[] contenido) {
        boolean esPdf = formato == FormatoReporte.PDF;
        String archivo = nombreBase + "-" + LocalDate.now(ZONA_LIMA) + (esPdf ? ".pdf" : ".xlsx");
        // El PDF se abre en el navegador; el Excel se descarga
        ContentDisposition disposicion = esPdf
                ? ContentDisposition.inline().filename(archivo).build()
                : ContentDisposition.attachment().filename(archivo).build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposicion.toString())
                .contentType(esPdf ? MediaType.APPLICATION_PDF : MediaType.parseMediaType(ExcelGenerator.TIPO_MIME))
                .body(contenido);
    }
}
