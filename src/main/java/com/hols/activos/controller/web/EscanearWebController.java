package com.hols.activos.controller.web;

import com.hols.activos.constant.Permisos;
import com.hols.activos.service.EquipoConsultaService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Optional;
import java.util.UUID;

/**
 * Pantalla 11: escanear el QR del equipo desde el celular (CU-03, RC-05).
 * <p>
 * Cada etiqueta lleva QR_BASE_URL + /q/{uuid}. Si el técnico la lee con la cámara
 * normal del celular, se abre esa ruta y llega directo a la ficha (pide login si no
 * tiene sesión). La pantalla /escanear hace lo mismo desde el navegador.
 */
@Controller
public class EscanearWebController {

    private final EquipoConsultaService consultas;

    public EscanearWebController(EquipoConsultaService consultas) {
        this.consultas = consultas;
    }

    @GetMapping("/escanear")
    @PreAuthorize(Permisos.EQUIPO_VER)
    public String escanear() {
        return "escanear/index";
    }

    /** Destino del QR. Un UUID de otra empresa responde 404 igual que uno inexistente. */
    @GetMapping("/q/{codigoQr}")
    @PreAuthorize(Permisos.EQUIPO_VER)
    public String abrirQr(@PathVariable UUID codigoQr) {
        return "redirect:/equipos/" + consultas.fichaPorQr(codigoQr).idEquipo();
    }

    /** Respaldo cuando la etiqueta no se lee: código EQ o número de serie. */
    @GetMapping("/escanear/buscar")
    @PreAuthorize(Permisos.EQUIPO_VER)
    public String buscar(@RequestParam(required = false) String codigo, RedirectAttributes flash) {
        Optional<Integer> id = consultas.idPorCodigoOSerie(codigo);
        if (id.isPresent()) {
            return "redirect:/equipos/" + id.get();
        }
        flash.addFlashAttribute("error", "No hay un equipo con ese código o serie exacta; revisa los parecidos.");
        String destino = UriComponentsBuilder.fromPath("/equipos")
                .queryParamIfPresent("q", Optional.ofNullable(codigo).map(String::trim).filter(s -> !s.isEmpty()))
                .encode()
                .toUriString();
        return "redirect:" + destino;
    }
}
