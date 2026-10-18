package com.hols.activos.controller.web;

import com.hols.activos.constant.Permisos;
import com.hols.activos.exception.NegocioException;
import com.hols.activos.model.dto.ReporteDTO.FiltroInventario;
import com.hols.activos.model.dto.ReporteDTO.PorCliente;
import com.hols.activos.service.CatalogoService;
import com.hols.activos.service.ClienteService;
import com.hols.activos.service.ReporteService;
import com.hols.activos.util.ExcelGenerator;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Pantalla 08: reportes (CU-12, CU-13, CU-14). Cada pestaña es un reporte y
 * se puede bajar en Excel con los mismos filtros que se están viendo.
 */
@Controller
@RequestMapping("/reportes")
@PreAuthorize(Permisos.REPORTE_VER)
public class ReporteWebController {

    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");
    private static final int DIAS_POR_DEFECTO = 30;

    private final ReporteService reportes;
    private final CatalogoService catalogo;
    private final ClienteService clientes;

    public ReporteWebController(ReporteService reportes, CatalogoService catalogo, ClienteService clientes) {
        this.reportes = reportes;
        this.catalogo = catalogo;
        this.clientes = clientes;
    }

    /** Filtros de todas las pestañas; cada reporte usa los suyos. */
    public record Filtro(
            String vista,
            Integer cliente,
            Short tipo,
            String estado,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {

        public Filtro {
            vista = vista == null || vista.isBlank() ? "cliente" : vista;
            estado = estado == null || estado.isBlank() ? null : estado;
        }

        FiltroInventario inventario() {
            return new FiltroInventario(cliente, tipo, null, estado, desde, hasta);
        }

        /** Por técnico siempre tiene rango: por defecto los últimos 30 días. */
        Filtro conRangoPorDefecto() {
            LocalDate fin = hasta != null ? hasta : LocalDate.now(ZONA_LIMA);
            LocalDate inicio = desde != null ? desde : fin.minusDays(DIAS_POR_DEFECTO);
            return new Filtro(vista, cliente, tipo, estado, inicio, fin);
        }
    }

    @GetMapping
    public String reportes(Filtro filtro, Model model) {
        Filtro efectivo = "tecnico".equals(filtro.vista()) ? filtro.conRangoPorDefecto() : filtro;
        model.addAttribute("filtro", efectivo);
        model.addAttribute("disponibilidad", reportes.disponibilidad());
        try {
            switch (efectivo.vista()) {
                case "tecnico" -> model.addAttribute("entregas", reportes.porTecnico(efectivo.desde(), efectivo.hasta()));
                case "inventario" -> {
                    model.addAttribute("inventario", reportes.inventario(efectivo.inventario()));
                    model.addAttribute("tipos", catalogo.tiposEquipo());
                    model.addAttribute("clientes", clientes.listar());
                }
                default -> {
                    List<PorCliente> porCliente = reportes.porCliente();
                    model.addAttribute("porCliente", porCliente);
                    model.addAttribute("maximo", porCliente.stream().mapToLong(PorCliente::total).max().orElse(0));
                }
            }
        } catch (NegocioException e) {
            // Filtros inválidos (ej. "hasta" antes de "desde"): se avisa sin salir de la página
            model.addAttribute("error", e.getMessage());
        }
        return "reportes/index";
    }

    @GetMapping("/excel")
    public ResponseEntity<byte[]> excel(Filtro filtro) {
        byte[] archivo = switch (filtro.vista()) {
            case "tecnico" -> {
                Filtro conRango = filtro.conRangoPorDefecto();
                yield reportes.porTecnicoXlsx(conRango.desde(), conRango.hasta());
            }
            case "inventario" -> reportes.inventarioXlsx(filtro.inventario());
            default -> reportes.porClienteXlsx();
        };
        String nombre = "reporte-" + filtro.vista() + "-" + LocalDate.now(ZONA_LIMA) + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(nombre).build().toString())
                .contentType(MediaType.parseMediaType(ExcelGenerator.TIPO_MIME))
                .body(archivo);
    }
}
