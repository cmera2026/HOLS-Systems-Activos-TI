package com.hols.activos.dao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/**
 * Archivos en una carpeta del servidor (STORAGE_DIR). Pensado para desarrollo
 * mientras no se tenga la cuenta de Supabase.
 * <p>
 * Ojo en Railway: el disco del contenedor se borra en cada despliegue, así que
 * ahí haría falta un volumen o pasar a Supabase Storage.
 */
@Repository
@ConditionalOnProperty(name = "app.storage.tipo", havingValue = "local", matchIfMissing = true)
public class ArchivoDAOLocal implements ArchivoDAO {

    private static final Logger log = LoggerFactory.getLogger(ArchivoDAOLocal.class);

    private final Path raiz;

    public ArchivoDAOLocal(@Value("${app.storage.dir}") String carpeta) {
        this.raiz = Path.of(carpeta).toAbsolutePath().normalize();
        log.info("Archivos guardados en {}", raiz);
    }

    @Override
    public void guardar(String ruta, byte[] contenido) {
        Path destino = resolver(ruta);
        try {
            Files.createDirectories(destino.getParent());
            // Se escribe en un temporal y luego se mueve: nunca queda un archivo a medias
            Path temporal = Files.createTempFile(destino.getParent(), "subida-", ".tmp");
            Files.write(temporal, contenido);
            Files.move(temporal, destino, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar el archivo " + ruta, e);
        }
    }

    @Override
    public Optional<byte[]> leer(String ruta) {
        try {
            return Optional.of(Files.readAllBytes(resolver(ruta)));
        } catch (NoSuchFileException e) {
            return Optional.empty();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer el archivo " + ruta, e);
        }
    }

    @Override
    public void eliminar(String ruta) {
        try {
            Files.deleteIfExists(resolver(ruta));
        } catch (IOException e) {
            // No se corta la operación por esto, pero queda en el log para limpiarlo a mano
            log.warn("No se pudo borrar el archivo {}: {}", ruta, e.getMessage());
        }
    }

    /** Evita rutas como "../../etc/passwd": todo tiene que quedar dentro de la raíz. */
    Path resolver(String ruta) {
        Path destino = raiz.resolve(ruta).normalize();
        if (!destino.startsWith(raiz) || destino.equals(raiz)) {
            throw new IllegalArgumentException("Ruta de archivo no permitida: " + ruta);
        }
        return destino;
    }
}
