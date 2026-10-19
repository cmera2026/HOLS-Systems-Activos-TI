package com.hols.activos.controller.web;

import com.hols.activos.service.PanelService;
import com.hols.activos.service.ReporteService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Pantalla 02: panel principal. Es la página de entrada de todos los roles;
 * los indicadores solo se cargan si el usuario puede ver equipos (el auditor no).
 */
@Controller
public class PanelWebController {

    private static final String PERMISO_INDICADORES = "EQUIPO_VER";
    private static final String ROL_ADMINISTRADOR = "ROL_ADMINISTRADOR";

    private final PanelService service;
    private final ReporteService reportes;

    public PanelWebController(PanelService service, ReporteService reportes) {
        this.service = service;
        this.reportes = reportes;
    }

    @GetMapping("/")
    public String panel(Authentication auth, Model model) {
        if (tiene(auth, PERMISO_INDICADORES)) {
            model.addAttribute("panel", service.panel());   // Modelo
        }
        // Cobro mensual estimado del plan (Lean Canvas): solo para el Administrador
        if (tiene(auth, ROL_ADMINISTRADOR)) {
            model.addAttribute("facturacion", reportes.facturacion());
        }
        return "panel/index";                                 // Vista
    }

    private static boolean tiene(Authentication auth, String autoridad) {
        return auth.getAuthorities().stream().anyMatch(a -> autoridad.equals(a.getAuthority()));
    }
}
