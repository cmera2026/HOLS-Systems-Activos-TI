package com.hols.activos.controller.api;

import com.hols.activos.constant.ApiRutas;
import com.hols.activos.constant.FormatoReporte;
import com.hols.activos.constant.Permisos;
import com.hols.activos.model.dto.ReporteDTO.Disponibilidad;
import com.hols.activos.model.dto.ReporteDTO.Facturacion;
import com.hols.activos.model.dto.ReporteDTO.FiltroInventario;
import com.hols.activos.service.ReporteService;
import com.hols.activos.util.Descargas;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Reportes SS-03. Cada uno acepta ?formato=json (por defecto), xlsx o pdf.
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
                () -> service.inventario(filtro), f -> service.exportarInventario(filtro, f));
    }

    @GetMapping("/por-cliente")
    public ResponseEntity<?> porCliente(@RequestParam(required = false) String formato) {
        return responder(formato, "equipos-por-cliente", service::porCliente, service::exportarPorCliente);
    }

    @GetMapping("/por-tecnico")
    public ResponseEntity<?> porTecnico(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) String formato) {
        return responder(formato, "entregas-por-tecnico",
                () -> service.porTecnico(desde, hasta), f -> service.exportarPorTecnico(desde, hasta, f));
    }

    /** Cobro mensual estimado (Lean Canvas). El método pide el rol y deja de lado REPORTE_VER. */
    @GetMapping("/facturacion")
    @PreAuthorize(Permisos.SOLO_ADMINISTRADOR)
    public Facturacion facturacion() {
        return service.facturacion();
    }

    private static ResponseEntity<?> responder(String formato, String nombreArchivo,
                                               Supplier<?> json, Function<FormatoReporte, byte[]> archivo) {
        FormatoReporte elegido = FormatoReporte.desde(formato);
        if (elegido == FormatoReporte.JSON) {
            return ResponseEntity.ok(json.get());
        }
        return Descargas.reporte(nombreArchivo, elegido, archivo.apply(elegido));
    }
}
