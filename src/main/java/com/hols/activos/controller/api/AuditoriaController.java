package com.hols.activos.controller.api;

import com.hols.activos.constant.ApiRutas;
import com.hols.activos.constant.Permisos;
import com.hols.activos.model.dto.AuditoriaDTO.Item;
import com.hols.activos.model.dto.PaginaRespuesta;
import com.hols.activos.service.AuditoriaService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** Solo GET: la auditoría no se crea, edita ni borra desde la API (CU-18). */
@RestController
@RequestMapping(ApiRutas.AUDITORIA)
public class AuditoriaController {

    private final AuditoriaService service;

    public AuditoriaController(AuditoriaService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(Permisos.AUDITORIA_VER)
    public PaginaRespuesta<Item> buscar(
            @RequestParam(required = false) Integer usuario,
            @RequestParam(required = false) String tabla,
            @RequestParam(required = false) String accion,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "1") int pagina) {
        return service.buscar(usuario, tabla, accion, desde, hasta, pagina);
    }
}
