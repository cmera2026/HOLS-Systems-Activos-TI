package com.hols.activos.controller.web;

import com.hols.activos.service.PanelService;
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

    private final PanelService service;

    public PanelWebController(PanelService service) {
        this.service = service;
    }

    @GetMapping("/")
    public String panel(Authentication auth, Model model) {
        boolean puedeVerEquipos = auth.getAuthorities().stream()
                .anyMatch(a -> PERMISO_INDICADORES.equals(a.getAuthority()));
        if (puedeVerEquipos) {
            model.addAttribute("panel", service.panel());   // Modelo
        }
        return "panel/index";                                 // Vista
    }
}
