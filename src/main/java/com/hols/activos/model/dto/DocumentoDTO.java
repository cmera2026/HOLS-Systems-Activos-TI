package com.hols.activos.model.dto;

import java.util.Arrays;

public final class DocumentoDTO {

    private DocumentoDTO() {
    }

    /** Campos del formulario multipart que acompañan al archivo. */
    public record Subida(Short idTipoDocumento, Integer idAsignacion, String descripcion) {
    }

    /** El archivo tal como llegó, sin depender de clases web en el servicio. */
    public record ArchivoEntrante(String nombreOriginal, byte[] contenido) {

        // byte[] se compara por contenido, no por referencia (Sonar java:S6218)
        private Object[] campos() {
            return new Object[]{nombreOriginal, contenido};
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof ArchivoEntrante otro && Arrays.deepEquals(campos(), otro.campos());
        }

        @Override
        public int hashCode() {
            return Arrays.deepHashCode(campos());
        }

        @Override
        public String toString() {
            return "ArchivoEntrante[" + nombreOriginal + ", " + (contenido == null ? 0 : contenido.length) + " bytes]";
        }
    }

    public record ArchivoDescarga(String nombre, String tipoMime, byte[] contenido) {

        // byte[] se compara por contenido, no por referencia (Sonar java:S6218)
        private Object[] campos() {
            return new Object[]{nombre, tipoMime, contenido};
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof ArchivoDescarga otro && Arrays.deepEquals(campos(), otro.campos());
        }

        @Override
        public int hashCode() {
            return Arrays.deepHashCode(campos());
        }

        @Override
        public String toString() {
            return "ArchivoDescarga[" + nombre + ", " + tipoMime + ", " + (contenido == null ? 0 : contenido.length) + " bytes]";
        }
    }
}
