package com.hols.activos.controller.api;

import com.hols.activos.constant.ApiRutas;
import com.hols.activos.constant.Permisos;
import com.hols.activos.model.dto.AsignacionDTO.Creada;
import com.hols.activos.model.dto.AsignacionDTO.Devolucion;
import com.hols.activos.model.dto.AsignacionDTO.Devuelta;
import com.hols.activos.model.dto.AsignacionDTO.Item;
import com.hols.activos.model.dto.AsignacionDTO.Registro;
import com.hols.activos.service.ActaService;
import com.hols.activos.service.ActaService.ActaPdf;
import com.hols.activos.service.AsignacionService;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/** Asignaciones (SS-02): CU-07, CU-08, CU-09 y CU-11. */
@RestController
@RequestMapping(ApiRutas.ASIGNACIONES)
public class AsignacionController {

    private final AsignacionService service;
    private final ActaService actaService;

    public AsignacionController(AsignacionService service, ActaService actaService) {
        this.service = service;
        this.actaService = actaService;
    }

    @GetMapping
    @PreAuthorize(Permisos.HISTORIAL_VER)
    public List<Item> listar(@RequestParam(required = false) Boolean activa,
                             @RequestParam(required = false) Integer cliente,
                             @RequestParam(required = false) Integer tecnico) {
        return service.listar(activa, cliente, tecnico);
    }

    @GetMapping("/{id}")
    @PreAuthorize(Permisos.HISTORIAL_VER)
    public Item obtener(@PathVariable Integer id) {
        return service.obtener(id);
    }

    @PostMapping
    @PreAuthorize(Permisos.ASIG_CREAR)
    public ResponseEntity<Creada> asignar(@Valid @RequestBody Registro datos) {
        Creada creada = service.asignar(datos);
        return ResponseEntity.created(URI.create(ApiRutas.ASIGNACIONES + "/" + creada.idAsignacion())).body(creada);
    }

    @PatchMapping("/{id}/devolucion")
    @PreAuthorize(Permisos.ASIG_DEVOLVER)
    public Devuelta devolver(@PathVariable Integer id, @Valid @RequestBody Devolucion datos) {
        return service.devolver(id, datos);
    }

    /** CU-08. Con ?guardar=true el acta además queda como documento del equipo. */
    @GetMapping(value = "/{id}/acta.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize(Permisos.ACTA_GENERAR)
    public ResponseEntity<byte[]> acta(@PathVariable Integer id,
                                       @RequestParam(defaultValue = "false") boolean guardar) {
        return pdf(actaService.generar(id, guardar));
    }

    @GetMapping(value = "/{id}/acta-devolucion.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize(Permisos.ACTA_GENERAR)
    public ResponseEntity<byte[]> actaDevolucion(@PathVariable Integer id,
                                                 @RequestParam(defaultValue = "false") boolean guardar) {
        return pdf(actaService.generarDevolucion(id, guardar));
    }

    private static ResponseEntity<byte[]> pdf(ActaPdf acta) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(acta.numero() + ".pdf").build().toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(acta.contenido());
    }
}
