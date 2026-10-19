package com.hols.activos.controller.web;

import com.hols.activos.constant.CodigoError;
import com.hols.activos.constant.Permisos;
import com.hols.activos.exception.NegocioException;
import com.hols.activos.model.dto.ClienteDTO;
import com.hols.activos.model.dto.EquipoDTO.Creado;
import com.hols.activos.model.dto.EquipoDTO.Ficha;
import com.hols.activos.model.dto.EquipoDTO.Resumen;
import com.hols.activos.model.dto.EquipoEdicionForm;
import com.hols.activos.model.dto.EquipoForm;
import com.hols.activos.model.dto.PaginaRespuesta;
import com.hols.activos.model.dto.ReporteDTO.Disponibilidad;
import com.hols.activos.service.CatalogoService;
import com.hols.activos.service.ClienteService;
import com.hols.activos.service.EquipoConsultaService;
import com.hols.activos.service.EquipoService;
import com.hols.activos.service.ReporteService;
import jakarta.validation.Valid;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Pantallas 03 y 05: buscador de equipos (CU-02) y registro de un equipo nuevo (CU-01). */
@Controller
@RequestMapping("/equipos")
public class EquipoWebController {

    private final EquipoConsultaService consultas;
    private final EquipoService service;
    private final CatalogoService catalogo;
    private final ClienteService clientes;
    private final ReporteService reportes;

    public EquipoWebController(EquipoConsultaService consultas, EquipoService service, CatalogoService catalogo,
                               ClienteService clientes, ReporteService reportes) {
        this.consultas = consultas;
        this.service = service;
        this.catalogo = catalogo;
        this.clientes = clientes;
        this.reportes = reportes;
    }

    /** Filtros del buscador tal como llegan en la URL. */
    public record Filtro(String q, String estado, Short tipo, Integer cliente) {

        public Filtro {
            q = StringUtils.trimToNull(q);
            estado = StringUtils.trimToNull(estado);
        }

        /** URL de esta búsqueda cambiando solo el estado o la página. */
        public String url(String otroEstado, int pagina) {
            return UriComponentsBuilder.fromPath("/equipos")
                    .queryParamIfPresent("q", Optional.ofNullable(q))
                    .queryParamIfPresent("estado", Optional.ofNullable(otroEstado))
                    .queryParamIfPresent("tipo", Optional.ofNullable(tipo))
                    .queryParamIfPresent("cliente", Optional.ofNullable(cliente))
                    .queryParamIfPresent("pagina", pagina > 1 ? Optional.of(pagina) : Optional.empty())
                    .encode()
                    .toUriString();
        }
    }

    @GetMapping
    @PreAuthorize(Permisos.EQUIPO_VER)
    public String lista(@RequestParam(required = false) String q,
                        @RequestParam(required = false) String estado,
                        @RequestParam(required = false) Short tipo,
                        @RequestParam(required = false) Integer cliente,
                        @RequestParam(defaultValue = "1") int pagina,
                        Model model) {
        Filtro filtro = new Filtro(q, estado, tipo, cliente);
        PaginaRespuesta<Resumen> resultado = consultas.buscar(filtro.q(), filtro.estado(), tipo, cliente, pagina);

        model.addAttribute("filtro", filtro);
        model.addAttribute("resultado", resultado);
        model.addAttribute("chips", chipsDeEstado(filtro, reportes.disponibilidad()));
        model.addAttribute("tipos", catalogo.tiposEquipo());
        model.addAttribute("clientes", clientes.listar());
        model.addAttribute("hayAnterior", resultado.pagina() > 1);
        model.addAttribute("haySiguiente", (long) resultado.pagina() * resultado.porPagina() < resultado.total());
        model.addAttribute("urlAnterior", filtro.url(filtro.estado(), resultado.pagina() - 1));
        model.addAttribute("urlSiguiente", filtro.url(filtro.estado(), resultado.pagina() + 1));
        return "equipos/lista";
    }

    // ------------------------------------------------------------ registro (CU-01)

    // Solo se aceptan estos campos del formulario (evita mass assignment)
    @InitBinder("equipo")
    void camposPermitidos(WebDataBinder binder) {
        binder.setAllowedFields("idTipo", "idModelo", "numeroSerie", "idClientePropietario", "especificaciones",
                "fechaCompra", "costoCompra", "fechaFinGarantia");
    }

    @GetMapping("/nuevo")
    @PreAuthorize(Permisos.EQUIPO_CREAR)
    public String nuevo(Model model) {
        model.addAttribute("equipo", new EquipoForm());
        return formulario(model);
    }

    @PostMapping
    @PreAuthorize(Permisos.EQUIPO_CREAR)
    public String registrar(@Valid @ModelAttribute("equipo") EquipoForm form, BindingResult resultado,
                            Model model, RedirectAttributes flash) {
        if (resultado.hasErrors()) {
            return formulario(model);
        }
        try {
            Creado creado = service.registrar(form.aRegistro());
            flash.addFlashAttribute("exito", "Equipo " + creado.codigoActivo()
                    + " registrado. Ya puedes imprimir su etiqueta QR.");
            return "redirect:/equipos/" + creado.idEquipo();
        } catch (NegocioException e) {
            // La serie repetida se marca en su campo; el resto va arriba del formulario
            if (CodigoError.SERIE_DUPLICADA.equals(e.getCodigo())) {
                resultado.rejectValue("numeroSerie", e.getCodigo(), e.getMessage());
            } else {
                resultado.reject(e.getCodigo(), e.getMessage());
            }
            return formulario(model);
        }
    }

    // ------------------------------------------------------- edición de un equipo

    // La edición acepta además observaciones; modelo y serie no se cambian
    @InitBinder("edicion")
    void camposEdicion(WebDataBinder binder) {
        binder.setAllowedFields("idClientePropietario", "especificaciones", "fechaCompra", "costoCompra",
                "fechaFinGarantia", "observaciones");
    }

    @GetMapping("/{id}/editar")
    @PreAuthorize(Permisos.EQUIPO_EDITAR)
    public String editar(@PathVariable Integer id, Model model) {
        Ficha ficha = consultas.ficha(id);
        model.addAttribute("edicion", EquipoEdicionForm.desde(ficha));
        return formularioEdicion(model, ficha);
    }

    @PostMapping("/{id}")
    @PreAuthorize(Permisos.EQUIPO_EDITAR)
    public String actualizar(@PathVariable Integer id, @Valid @ModelAttribute("edicion") EquipoEdicionForm form,
                             BindingResult resultado, Model model, RedirectAttributes flash) {
        if (!resultado.hasErrors()) {
            try {
                service.editar(id, form.aEdicion());
                flash.addFlashAttribute("exito", "Datos del equipo actualizados.");
                return "redirect:/equipos/" + id;
            } catch (NegocioException e) {
                resultado.reject(e.getCodigo(), e.getMessage());
            }
        }
        return formularioEdicion(model, consultas.ficha(id));
    }

    private String formularioEdicion(Model model, Ficha ficha) {
        model.addAttribute("equipoActual", ficha);
        model.addAttribute("clientes", clientes.listar().stream().filter(ClienteDTO.Item::activo).toList());
        return "equipos/editar";
    }

    private String formulario(Model model) {
        model.addAttribute("tipos", catalogo.tiposEquipo());
        model.addAttribute("modelos", catalogo.modelos(null, null));
        model.addAttribute("clientes", clientes.listar().stream().filter(ClienteDTO.Item::activo).toList());
        return "equipos/formulario";
    }

    /** "Todos · 11", "Disponible · 4"...: cada chip filtra por su estado sin perder los demás filtros. */
    private static Map<String, Chip> chipsDeEstado(Filtro filtro, Disponibilidad disponibilidad) {
        Map<String, Chip> chips = new LinkedHashMap<>();
        chips.put("TODOS", new Chip(null, disponibilidad.total(), filtro.url(null, 1), filtro.estado() == null));
        disponibilidad.estados().forEach(e -> chips.put(e.estado(), new Chip(e.estado(), e.cantidad(),
                filtro.url(e.estado(), 1), e.estado().equalsIgnoreCase(String.valueOf(filtro.estado())))));
        return chips;
    }

    public record Chip(String estado, long cantidad, String url, boolean activo) {
    }
}
