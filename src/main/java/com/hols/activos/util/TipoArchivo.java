package com.hols.activos.util;

import java.util.Arrays;
import java.util.Optional;

/**
 * Tipos de archivo aceptados (RNF-S07). El tipo se detecta por los primeros
 * bytes del archivo y no por la extensión ni por lo que diga el navegador,
 * que se pueden falsificar.
 */
public enum TipoArchivo {

    PDF("application/pdf", "pdf", new byte[]{'%', 'P', 'D', 'F', '-'}),
    JPG("image/jpeg", "jpg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
    PNG("image/png", "png", new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A});

    /** Máximo permitido por la API y por el CHECK de documentos.tamano_bytes. */
    public static final int TAMANO_MAXIMO = 10 * 1024 * 1024;

    private final String mime;
    private final String extension;
    private final byte[] firma;

    TipoArchivo(String mime, String extension, byte[] firma) {
        this.mime = mime;
        this.extension = extension;
        this.firma = firma;
    }

    public String mime() {
        return mime;
    }

    public String extension() {
        return extension;
    }

    public static Optional<TipoArchivo> detectar(byte[] contenido) {
        return Arrays.stream(values()).filter(t -> t.coincide(contenido)).findFirst();
    }

    private boolean coincide(byte[] contenido) {
        if (contenido == null || contenido.length < firma.length) {
            return false;
        }
        return Arrays.equals(contenido, 0, firma.length, firma, 0, firma.length);
    }
}
