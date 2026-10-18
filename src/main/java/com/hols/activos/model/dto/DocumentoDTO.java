package com.hols.activos.model.dto;

public final class DocumentoDTO {

    private DocumentoDTO() {
    }

    /** Campos del formulario multipart que acompañan al archivo. */
    public record Subida(Short idTipoDocumento, Integer idAsignacion, String descripcion) {
    }

    /** El archivo tal como llegó, sin depender de clases web en el servicio. */
    public record ArchivoEntrante(String nombreOriginal, byte[] contenido) {
    }

    public record ArchivoDescarga(String nombre, String tipoMime, byte[] contenido) {
    }
}
