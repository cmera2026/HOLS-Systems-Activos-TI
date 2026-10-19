package com.hols.activos.controller.web;

import com.hols.activos.constant.Permisos;
import com.hols.activos.model.dto.DocumentoDTO.ArchivoDescarga;
import com.hols.activos.service.ActaService;
import com.hols.activos.service.ActaService.ActaPdf;
import com.hols.activos.service.DocumentoService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.nio.charset.StandardCharsets;

/** Descargas desde las páginas: documentos del equipo (CU-06) y acta de entrega (CU-08). */
@Controller
public class DocumentoWebController {

    private final DocumentoService documentos;
    private final ActaService actas;

    public DocumentoWebController(DocumentoService documentos, ActaService actas) {
        this.documentos = documentos;
        this.actas = actas;
    }

    @GetMapping("/documentos/{id}")
    @PreAuthorize(Permisos.DOC_VER)
    public ResponseEntity<byte[]> descargar(@PathVariable Integer id) {
        ArchivoDescarga archivo = documentos.descargar(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(archivo.nombre(), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(archivo.tipoMime()))
                .body(archivo.contenido());
    }

    /** Se abre en el navegador para verlo o imprimirlo; no se guarda como documento. */
    @GetMapping("/asignaciones/{id}/acta.pdf")
    @PreAuthorize(Permisos.ACTA_GENERAR)
    public ResponseEntity<byte[]> acta(@PathVariable Integer id) {
        return pdf(actas.generar(id, false));
    }

    @GetMapping("/asignaciones/{id}/acta-devolucion.pdf")
    @PreAuthorize(Permisos.ACTA_GENERAR)
    public ResponseEntity<byte[]> actaDevolucion(@PathVariable Integer id) {
        return pdf(actas.generarDevolucion(id, false));
    }

    private static ResponseEntity<byte[]> pdf(ActaPdf acta) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(acta.numero() + ".pdf").build().toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(acta.contenido());
    }
}
