package com.hols.activos.dao;

import java.util.Optional;

/**
 * Dónde viven físicamente los archivos (actas, facturas, fotos).
 * La BD solo guarda la ruta; el servicio no sabe si el archivo está en una
 * carpeta local o en Supabase Storage.
 * <p>
 * Hoy se usa {@link ArchivoDAOLocal}. Para pasar a Supabase basta con crear
 * otra implementación y cambiar app.storage.tipo.
 */
public interface ArchivoDAO {

    /** Guarda el contenido en la ruta indicada (relativa, ej. tenant-1/equipos/5/abc-factura.pdf). */
    void guardar(String ruta, byte[] contenido);

    Optional<byte[]> leer(String ruta);

    void eliminar(String ruta);
}
