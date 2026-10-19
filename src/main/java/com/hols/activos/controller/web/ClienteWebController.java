package com.hols.activos.controller.web;

import com.hols.activos.constant.CodigoError;
import com.hols.activos.constant.Permisos;
import com.hols.activos.exception.NegocioException;
import com.hols.activos.model.dto.ClienteDTO.ColaboradorItem;
import com.hols.activos.model.dto.ClienteDTO.Item;
import com.hols.activos.model.dto.ClienteForm;
import com.hols.activos.model.dto.ColaboradorForm;
import com.hols.activos.service.ClienteService;
import jakarta.validation.Valid;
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

/**
 * Empresas cliente y sus colaboradores. No estaba en el prototipo, pero sin
 * esta pantalla no se podría registrar a quién se le entregan los equipos.
 */
@Controller
@RequestMapping("/clientes")
@PreAuthorize(Permisos.CLIENTE_GESTIONAR)
public class ClienteWebController {

    private final ClienteService clientes;

    public ClienteWebController(ClienteService clientes) {
        this.clientes = clientes;
    }

    // Solo se aceptan estos campos de cada formulario (evita mass assignment)
    @InitBinder("cliente")
    void camposCliente(WebDataBinder binder) {
        binder.setAllowedFields("ruc", "razonSocial", "contactoNombre", "contactoEmail", "telefono", "direccion",
                "activo");
    }

    @InitBinder("colaborador")
    void camposColaborador(WebDataBinder binder) {
        binder.setAllowedFields("numeroDocumento", "nombres", "apellidos", "cargo", "area", "email");
    }

    @GetMapping
    public String lista(Model model) {
        model.addAttribute("clientes", clientes.listar());
        return "clientes/lista";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("cliente", new ClienteForm());
        return formulario(model, null);
    }

    @PostMapping
    public String registrar(@Valid @ModelAttribute("cliente") ClienteForm form, BindingResult resultado,
                            Model model, RedirectAttributes flash) {
        if (resultado.hasErrors()) {
            return formulario(model, null);
        }
        try {
            Item creado = clientes.registrar(form.aRegistro());
            flash.addFlashAttribute("exito", "Cliente " + creado.razonSocial() + " registrado. Agrega sus colaboradores.");
            return "redirect:/clientes/" + creado.idCliente();
        } catch (NegocioException e) {
            rechazar(resultado, e);
            return formulario(model, null);
        }
    }

    /** Ficha del cliente: sus datos y sus colaboradores. */
    @GetMapping("/{id}")
    public String ficha(@PathVariable Integer id, Model model) {
        model.addAttribute("datos", clientes.obtener(id));
        model.addAttribute("colaboradores", clientes.colaboradores(id));
        if (!model.containsAttribute("colaborador")) {
            model.addAttribute("colaborador", new ColaboradorForm());
        }
        return "clientes/ficha";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Integer id, Model model) {
        model.addAttribute("cliente", ClienteForm.desde(clientes.obtener(id)));
        return formulario(model, id);
    }

    @PostMapping("/{id}")
    public String actualizar(@PathVariable Integer id, @Valid @ModelAttribute("cliente") ClienteForm form,
                             BindingResult resultado, Model model, RedirectAttributes flash) {
        if (resultado.hasErrors()) {
            return formulario(model, id);
        }
        try {
            clientes.editar(id, form.aEdicion());
            flash.addFlashAttribute("exito", "Datos del cliente actualizados.");
            return "redirect:/clientes/" + id;
        } catch (NegocioException e) {
            rechazar(resultado, e);
            return formulario(model, id);
        }
    }

    @PostMapping("/{id}/colaboradores")
    public String agregarColaborador(@PathVariable Integer id,
                                     @Valid @ModelAttribute("colaborador") ColaboradorForm form,
                                     BindingResult resultado, Model model, RedirectAttributes flash) {
        if (!resultado.hasErrors()) {
            try {
                ColaboradorItem creado = clientes.registrarColaborador(id, form.aRegistro());
                flash.addFlashAttribute("exito", creado.nombres() + " " + creado.apellidos() + " agregado.");
                return "redirect:/clientes/" + id;
            } catch (NegocioException e) {
                if (CodigoError.DOCUMENTO_DUPLICADO.equals(e.getCodigo())) {
                    resultado.rejectValue("numeroDocumento", e.getCodigo(), e.getMessage());
                } else {
                    resultado.reject(e.getCodigo(), e.getMessage());
                }
            }
        }
        // Se vuelve a mostrar la ficha con el formulario y sus errores
        return ficha(id, model);
    }

    @PostMapping("/{id}/colaboradores/{idColaborador}/estado")
    public String cambiarEstadoColaborador(@PathVariable Integer id, @PathVariable Integer idColaborador,
                                           @RequestParam boolean activo, RedirectAttributes flash) {
        ColaboradorItem colaborador = clientes.cambiarEstadoColaborador(id, idColaborador, activo);
        flash.addFlashAttribute("exito", colaborador.nombres() + " " + colaborador.apellidos()
                + (activo ? " activado." : " desactivado."));
        return "redirect:/clientes/" + id;
    }

    private String formulario(Model model, Integer idCliente) {
        model.addAttribute("idCliente", idCliente);
        return "clientes/formulario";
    }

    private static void rechazar(BindingResult resultado, NegocioException e) {
        if (CodigoError.RUC_DUPLICADO.equals(e.getCodigo())) {
            resultado.rejectValue("ruc", e.getCodigo(), e.getMessage());
        } else {
            resultado.reject(e.getCodigo(), e.getMessage());
        }
    }
}
