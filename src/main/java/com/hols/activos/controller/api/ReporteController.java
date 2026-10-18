package com.hols.activos.controller.api;

import com.hols.activos.constant.ApiRutas;
import com.hols.activos.constant.FormatoReporte;
import com.hols.activos.constant.Permisos;
import com.hols.activos.model.dto.ReporteDTO.Disponibilidad;
import com.hols.activos.model.dto.ReporteDTO.FiltroInventario;
import com.hols.activos.service.ReporteService;
import com.hols.activos.util.ExcelGenerator;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.function.Supplier;

/**
 * Reportes SS-03. Cada uno acepta ?formato=json (por defecto) o xlsx.
 */
@RestController
@RequestMapping(ApiRutas.REPORTES)
@PreAuthorize(Permisos.REPORTE_VER)
public class ReporteController {

    private final ReporteService service;

    public ReporteController(ReporteService service) {
        this.service = service;
    }

    @GetMapping("/disponibilidad")
    public Disponibilidad disponibilidad() {
        return service.disponibilidad();
    }

    @GetMapping("/inventario")
    public ResponseEntity<?> inventario(
            @RequestParam(required = false) Integer cliente,
            @RequestParam(required = false) Short tipo,
            @RequestParam(required = false) String categoria,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) String formato) {
        FiltroInventario filtro = new FiltroInventario(cliente, tipo, categoria, estado, desde, hasta);
        return responder(formato, "inventario",
                () -> service.inventario(filtro), () -> service.inventarioXlsx(filtro));
    }

    @GetMapping("/por-cliente")
    public ResponseEntity<?> porCliente(@RequestParam(required = false) String formato) {
        return responder(formato, "equipos-por-cliente", service::porCliente, service::porClienteXlsx);
    }

    @GetMapping("/por-tecnico")
    public ResponseEntity<?> porTecnico(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) String formato) {
        return responder(formato, "entregas-por-tecnico",
                () -> service.porTecnico(desde, hasta), () -> service.porTecnicoXlsx(desde, hasta));
    }

    private static ResponseEntity<?> responder(String formato, String nombreArchivo,
                                               Supplier<?> json, Supplier<byte[]> xlsx) {
        if (FormatoReporte.desde(formato) == FormatoReporte.JSON) {
            return ResponseEntity.ok(json.get());
        }
        String archivo = nombreArchivo + "-" + LocalDate.now() + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(archivo).build().toString())
                .contentType(MediaType.parseMediaType(ExcelGenerator.TIPO_MIME))
                .body(xlsx.get());
    }
}
