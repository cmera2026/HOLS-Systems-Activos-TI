package com.hols.activos.controller.web;

import com.hols.activos.constant.CodigoError;
import com.hols.activos.util.PoliticaPassword;
import com.hols.activos.constant.Permisos;
import com.hols.activos.exception.NegocioException;
import com.hols.activos.model.dto.UsuarioDTO.Item;
import com.hols.activos.model.dto.UsuarioForm;
import com.hols.activos.service.UsuarioService;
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

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pantalla 09: usuarios (CU-16) y permisos por rol (CU-17). Solo el Administrador. */
@Controller
@RequestMapping("/usuarios")
public class UsuarioWebController {


    private final UsuarioService usuarios;

    public UsuarioWebController(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    // Solo se aceptan estos campos del formulario (evita mass assignment)
    @InitBinder("usuario")
    void camposPermitidos(WebDataBinder binder) {
        binder.setAllowedFields("nombres", "apellidos", "email", "password", "rol", "activo");
    }

    @GetMapping
    @PreAuthorize(Permisos.USUARIO_GESTIONAR)
    public String lista(Model model) {
        model.addAttribute("usuarios", usuarios.listar());
        model.addAttribute("matriz", usuarios.matrizPermisos());
        return "usuarios/lista";
    }

    @GetMapping("/nuevo")
    @PreAuthorize(Permisos.USUARIO_GESTIONAR)
    public String nuevo(Model model) {
        model.addAttribute("usuario", new UsuarioForm());
        return formulario(model, null);
    }

    @PostMapping
    @PreAuthorize(Permisos.USUARIO_GESTIONAR)
    public String registrar(@Valid @ModelAttribute("usuario") UsuarioForm form, BindingResult resultado,
                            Model model, RedirectAttributes flash) {
        validarPassword(form, resultado, true);
        if (resultado.hasErrors()) {
            return formulario(model, null);
        }
        try {
            Item creado = usuarios.registrar(form.aRegistro());
            flash.addFlashAttribute("exito", "Usuario " + creado.email() + " creado.");
            return "redirect:/usuarios";
        } catch (NegocioException e) {
            rechazar(resultado, e);
            return formulario(model, null);
        }
    }

    @GetMapping("/{id}/editar")
    @PreAuthorize(Permisos.USUARIO_GESTIONAR)
    public String editar(@PathVariable Integer id, Model model) {
        model.addAttribute("usuario", UsuarioForm.desde(usuarios.obtener(id)));
        return formulario(model, id);
    }

    @PostMapping("/{id}")
    @PreAuthorize(Permisos.USUARIO_GESTIONAR)
    public String actualizar(@PathVariable Integer id, @Valid @ModelAttribute("usuario") UsuarioForm form,
                             BindingResult resultado, Model model, RedirectAttributes flash) {
        validarPassword(form, resultado, false);
        if (resultado.hasErrors()) {
            return formulario(model, id);
        }
        try {
            Item editado = usuarios.editar(id, form.aEdicion());
            flash.addFlashAttribute("exito", "Usuario " + editado.email() + " actualizado.");
            return "redirect:/usuarios";
        } catch (NegocioException e) {
            rechazar(resultado, e);
            return formulario(model, id);
        }
    }

    /** Las casillas llegan como "ROL:PERMISO" (ej. TECNICO:EQUIPO_VER). */
    @PostMapping("/permisos")
    @PreAuthorize(Permisos.PERMISO_GESTIONAR)
    public String guardarPermisos(@RequestParam(name = "permiso", required = false) List<String> marcados,
                                  RedirectAttributes flash) {
        try {
            usuarios.guardarMatriz(agruparPorRol(marcados));
            flash.addFlashAttribute("exito", "Permisos guardados. Cada usuario los verá al volver a iniciar sesión.");
        } catch (NegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/usuarios#permisos";
    }

    static Map<String, Set<String>> agruparPorRol(List<String> marcados) {
        Map<String, Set<String>> porRol = new HashMap<>();
        if (marcados == null) {
            return porRol;
        }
        for (String valor : marcados) {
            String[] partes = valor.split(":", 2);
            if (partes.length == 2 && !partes[0].isBlank() && !partes[1].isBlank()) {
                porRol.computeIfAbsent(partes[0], r -> new HashSet<>()).add(partes[1]);
            }
        }
        return porRol;
    }

    private String formulario(Model model, Integer idUsuario) {
        model.addAttribute("idUsuario", idUsuario);
        model.addAttribute("roles", usuarios.roles());
        return "usuarios/formulario";
    }

    private static void validarPassword(UsuarioForm form, BindingResult resultado, boolean obligatoria) {
        if (!form.tienePassword()) {
            if (obligatoria) {
                resultado.rejectValue("password", "requerida", "Escribe una contraseña");
            }
            return;
        }
        String problema = PoliticaPassword.problema(form.getPassword(), form.getEmail());
        if (problema != null) {
            resultado.rejectValue("password", "debil", problema);
        }
    }

    private static void rechazar(BindingResult resultado, NegocioException e) {
        if (CodigoError.EMAIL_DUPLICADO.equals(e.getCodigo())) {
            resultado.rejectValue("email", e.getCodigo(), e.getMessage());
        } else {
            resultado.reject(e.getCodigo(), e.getMessage());
        }
    }
}
