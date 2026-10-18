package com.hols.activos.controller.web;

import com.hols.activos.constant.EstadoEquipo;
import com.hols.activos.constant.Permisos;
import com.hols.activos.exception.NegocioException;
import com.hols.activos.model.dto.DocumentoDTO.ArchivoEntrante;
import com.hols.activos.model.dto.DocumentoDTO.Subida;
import com.hols.activos.model.dto.EquipoDTO.CambioEstado;
import com.hols.activos.model.dto.EquipoDTO.Ficha;
import com.hols.activos.service.CatalogoService;
import com.hols.activos.service.DocumentoService;
import com.hols.activos.service.EquipoConsultaService;
import com.hols.activos.service.EquipoService;
import com.hols.activos.service.QrService;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;

/**
 * Pantalla 04: ficha del equipo (CU-03) y las acciones que se hacen desde ella:
 * cambio de estado (CU-10), subir documentos (CU-05) e imagen del QR (CU-04).
 * Cada acción vuelve a la ficha con un mensaje (patrón POST-redirect-GET).
 */
@Controller
@RequestMapping("/equipos/{id}")
public class FichaEquipoWebController {

    private final EquipoConsultaService consultas;
    private final EquipoService equipos;
    private final DocumentoService documentos;
    private final CatalogoService catalogo;
    private final QrService qr;

    public FichaEquipoWebController(EquipoConsultaService consultas, EquipoService equipos,
                                    DocumentoService documentos, CatalogoService catalogo, QrService qr) {
        this.consultas = consultas;
        this.equipos = equipos;
        this.documentos = documentos;
        this.catalogo = catalogo;
        this.qr = qr;
    }

    @GetMapping
    @PreAuthorize(Permisos.EQUIPO_VER)
    public String ficha(@PathVariable Integer id, Authentication auth, Model model) {
        Ficha ficha = consultas.ficha(id);
        model.addAttribute("equipo", ficha);
        // Historial y documentos tienen su propio permiso, igual que en la API
        if (tiene(auth, "HISTORIAL_VER")) {
            model.addAttribute("historial", consultas.historial(id));
        }
        if (tiene(auth, "DOC_VER")) {
            model.addAttribute("documentos", consultas.documentos(id));
        }
        model.addAttribute("idAsignacionAbierta", consultas.asignacionAbierta(id).orElse(null));
        model.addAttribute("estadosDestino", estadosDestino(ficha.estado()));
        model.addAttribute("tiposDocumento", catalogo.tiposDocumento());
        model.addAttribute("urlQr", qr.urlDe(ficha.codigoQr()));
        return "equipos/ficha";
    }

    /** Imagen del QR para la ficha y para imprimir la etiqueta. */
    @GetMapping(value = "/qr.png", produces = MediaType.IMAGE_PNG_VALUE)
    @PreAuthorize(Permisos.EQUIPO_VER)
    public ResponseEntity<byte[]> imagenQr(@PathVariable Integer id,
                                           @RequestParam(defaultValue = "300") int tamano) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePrivate())
                .body(qr.etiqueta(id, tamano));
    }

    @PostMapping("/estado")
    @PreAuthorize(Permisos.EQUIPO_ESTADO)
    public String cambiarEstado(@PathVariable Integer id,
                                @RequestParam String estado,
                                @RequestParam(required = false) String observacion,
                                RedirectAttributes flash) {
        try {
            equipos.cambiarEstado(id, new CambioEstado(estado, observacion));
            flash.addFlashAttribute("exito", "Estado actualizado. El cambio quedó en el historial.");
        } catch (NegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/equipos/" + id;
    }

    @PostMapping("/documentos")
    @PreAuthorize(Permisos.DOC_SUBIR)
    public String subirDocumento(@PathVariable Integer id,
                                 @RequestParam("archivo") MultipartFile archivo,
                                 @RequestParam Short idTipoDocumento,
                                 @RequestParam(required = false) String descripcion,
                                 RedirectAttributes flash) throws IOException {
        try {
            documentos.subir(id, new Subida(idTipoDocumento, null, descripcion),
                    new ArchivoEntrante(archivo.getOriginalFilename(), archivo.getBytes()));
            flash.addFlashAttribute("exito", "Documento adjuntado al equipo.");
        } catch (NegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/equipos/" + id + "#documentos";
    }

    private static boolean tiene(Authentication auth, String permiso) {
        return auth.getAuthorities().stream().anyMatch(a -> permiso.equals(a.getAuthority()));
    }

    /**
     * Estados a los que se puede pasar a mano desde el actual. Un equipo
     * asignado o descartado no se cambia aquí (ver fn_cambiar_estado_equipo).
     */
    static List<String> estadosDestino(String actual) {
        if (EstadoEquipo.ASIGNADO.name().equals(actual) || EstadoEquipo.DESCARTADO.name().equals(actual)) {
            return List.of();
        }
        return Arrays.stream(EstadoEquipo.values())
                .filter(e -> e != EstadoEquipo.ASIGNADO && !e.name().equals(actual))
                .map(Enum::name)
                .toList();
    }
}
