package com.hols.activos.controller.api;

import com.hols.activos.constant.ApiRutas;
import com.hols.activos.constant.Permisos;
import com.hols.activos.model.dto.DocumentoDTO.ArchivoDescarga;
import com.hols.activos.service.DocumentoService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

/**
 * Descarga de documentos (CU-06). Mientras los archivos estén en una carpeta
 * local se entregan directamente; con Supabase se podrá devolver una URL firmada.
 */
@RestController
@RequestMapping(ApiRutas.DOCUMENTOS)
public class DocumentoController {

    private final DocumentoService service;

    public DocumentoController(DocumentoService service) {
        this.service = service;
    }

    @GetMapping("/{id}/descarga")
    @PreAuthorize(Permisos.DOC_VER)
    public ResponseEntity<byte[]> descargar(@PathVariable Integer id) {
        ArchivoDescarga archivo = service.descargar(id);
        ContentDisposition adjunto = ContentDisposition.attachment()
                .filename(archivo.nombre(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, adjunto.toString())
                .contentType(MediaType.parseMediaType(archivo.tipoMime()))
                .body(archivo.contenido());
    }
}
