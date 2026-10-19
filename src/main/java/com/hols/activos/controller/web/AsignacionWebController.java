package com.hols.activos.controller.web;

import com.hols.activos.constant.EstadoEquipo;
import com.hols.activos.constant.Permisos;
import com.hols.activos.exception.NegocioException;
import com.hols.activos.model.dto.AsignacionDTO.Creada;
import com.hols.activos.model.dto.AsignacionDTO.Devolucion;
import com.hols.activos.model.dto.AsignacionDTO.Devuelta;
import com.hols.activos.model.dto.AsignacionDTO.Item;
import com.hols.activos.model.dto.AsignacionForm;
import com.hols.activos.model.dto.ClienteDTO;
import com.hols.activos.service.ActaService;
import com.hols.activos.service.AsignacionService;
import com.hols.activos.service.ClienteService;
import com.hols.activos.service.EquipoConsultaService;
import com.hols.activos.service.UsuarioService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

import java.util.ArrayList;
import java.util.List;

/**
 * Asignaciones (SS-02): listado (CU-11), nueva asignación (CU-07, pantalla 06)
 * y devolución (CU-09, pantalla 12, pensada para el celular del técnico).
 */
@Controller
@RequestMapping("/asignaciones")
public class AsignacionWebController {

    private static final Logger log = LoggerFactory.getLogger(AsignacionWebController.class);

    private final AsignacionService asignaciones;
    private final ActaService actas;
    private final EquipoConsultaService equipos;
    private final ClienteService clientes;
    private final UsuarioService usuarios;

    public AsignacionWebController(AsignacionService asignaciones, ActaService actas, EquipoConsultaService equipos,
                                   ClienteService clientes, UsuarioService usuarios) {
        this.asignaciones = asignaciones;
        this.actas = actas;
        this.equipos = equipos;
        this.clientes = clientes;
        this.usuarios = usuarios;
    }

    @GetMapping
    @PreAuthorize(Permisos.HISTORIAL_VER)
    public String lista(@RequestParam(required = false) Boolean activa, Model model) {
        model.addAttribute("asignaciones", asignaciones.listar(activa, null, null));
        model.addAttribute("activa", activa);
        return "asignaciones/lista";
    }

    // ------------------------------------------------------- nueva asignación

    // Solo se aceptan estos campos del formulario (evita mass assignment)
    @InitBinder("asignacion")
    void camposPermitidos(WebDataBinder binder) {
        binder.setAllowedFields("idEquipo", "idCliente", "idColaborador", "idTecnico", "fechaAsignacion",
                "ubicacion", "observaciones");
    }

    @GetMapping("/nueva")
    @PreAuthorize(Permisos.ASIG_CREAR)
    public String nueva(@RequestParam(required = false) Integer equipo, Model model) {
        model.addAttribute("asignacion", AsignacionForm.para(equipo));
        return formulario(model);
    }

    @PostMapping
    @PreAuthorize(Permisos.ASIG_CREAR)
    public String asignar(@Valid @ModelAttribute("asignacion") AsignacionForm form, BindingResult resultado,
                          Model model, RedirectAttributes flash) {
        if (resultado.hasErrors()) {
            return formulario(model);
        }
        Creada creada;
        try {
            creada = asignaciones.asignar(form.aRegistro());
        } catch (NegocioException e) {
            resultado.reject(e.getCodigo(), e.getMessage());
            return formulario(model);
        }
        flash.addFlashAttribute("exito", "Asignación registrada. " + guardarActa(creada.idAsignacion()));
        return "redirect:/equipos/" + form.getIdEquipo();
    }

    /**
     * El acta se genera en una transacción aparte: si fallara, la asignación
     * ya quedó guardada y el acta se puede volver a pedir desde la ficha.
     */
    private String guardarActa(Integer idAsignacion) {
        try {
            String numero = actas.generar(idAsignacion, true).numero();
            return "El acta " + numero + " quedó en los documentos del equipo.";
        } catch (RuntimeException e) {
            log.error("No se pudo guardar el acta de la asignación {}", idAsignacion, e);
            return "El acta no se pudo guardar; ábrela desde la ficha del equipo.";
        }
    }

    private String guardarActaDevolucion(Integer idAsignacion) {
        try {
            return "El acta " + actas.generarDevolucion(idAsignacion, true).numero() + " quedó en los documentos.";
        } catch (RuntimeException e) {
            log.error("No se pudo guardar el acta de devolución de la asignación {}", idAsignacion, e);
            return "El acta de devolución no se pudo guardar; ábrela desde Asignaciones.";
        }
    }

    private String formulario(Model model) {
        AsignacionForm form = (AsignacionForm) model.getAttribute("asignacion");
        if (form != null && form.getIdEquipo() != null) {
            model.addAttribute("equipo", equipos.ficha(form.getIdEquipo()));
        }
        model.addAttribute("disponibles",
                equipos.buscar(null, EstadoEquipo.DISPONIBLE.name(), null, null, 1).datos());
        model.addAttribute("clientes", clientes.listar().stream().filter(ClienteDTO.Item::activo).toList());
        model.addAttribute("colaboradores", clientes.colaboradoresDeLaEmpresa());
        model.addAttribute("tecnicos", usuarios.tecnicosActivos());
        return "asignaciones/formulario";
    }

    // ------------------------------------------------------------- devolución

    @GetMapping("/{id}/devolucion")
    @PreAuthorize(Permisos.ASIG_DEVOLVER)
    public String devolucion(@PathVariable Integer id, Model model, RedirectAttributes flash) {
        Item asignacion = asignaciones.obtener(id);
        if (!asignacion.activa()) {
            flash.addFlashAttribute("error", "Esa asignación ya fue devuelta.");
            return "redirect:/equipos/" + asignacion.idEquipo();
        }
        model.addAttribute("asignacion", asignacion);
        return "asignaciones/devolucion";
    }

    @PostMapping("/{id}/devolucion")
    @PreAuthorize(Permisos.ASIG_DEVOLVER)
    public String devolver(@PathVariable Integer id,
                           @RequestParam String condicion,
                           @RequestParam(required = false) List<String> revision,
                           @RequestParam(required = false) String observaciones,
                           RedirectAttributes flash) {
        Item asignacion = asignaciones.obtener(id);
        try {
            Devuelta devuelta = asignaciones.devolver(id,
                    new Devolucion(condicion, observacionCompleta(revision, observaciones)));
            flash.addFlashAttribute("exito", "Devolución registrada. El equipo quedó "
                    + EstadoEquipo.valueOf(devuelta.estadoEquipo()).texto() + ". " + guardarActaDevolucion(id));
        } catch (NegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/asignaciones/" + id + "/devolucion";
        }
        return "redirect:/equipos/" + asignacion.idEquipo();
    }

    /**
     * La revisión (checklist del prototipo) no tiene columna propia: se guarda
     * al inicio de las observaciones para que quede en el historial.
     */
    static String observacionCompleta(List<String> revision, String observaciones) {
        List<String> partes = new ArrayList<>();
        List<String> revisados = revision == null ? List.of() : revision.stream()
                .map(AsignacionWebController::itemRevision)
                .filter(s -> !s.isEmpty())
                .toList();
        if (!revisados.isEmpty()) {
            partes.add("Revisión: " + String.join(", ", revisados) + ".");
        }
        if (observaciones != null && !observaciones.isBlank()) {
            partes.add(observaciones.trim());
        }
        return partes.isEmpty() ? null : String.join(" ", partes);
    }

    // Lista cerrada: lo que venga en el request que no sea uno de estos se ignora
    private static String itemRevision(String codigo) {
        return switch (codigo) {
            case "FISICO" -> "estado físico revisado";
            case "ENCIENDE" -> "enciende y funciona";
            case "ACCESORIOS" -> "cargador y cables completos";
            default -> "";
        };
    }
}
