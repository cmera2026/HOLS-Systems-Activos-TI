package com.hols.activos.controller.web;

import com.hols.activos.constant.Permisos;
import com.hols.activos.exception.NegocioException;
import com.hols.activos.model.dto.AuditoriaDTO.Item;
import com.hols.activos.model.dto.PaginaRespuesta;
import com.hols.activos.service.AuditoriaService;
import com.hols.activos.service.UsuarioService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Pantalla 10: auditoría (CU-18). Solo lectura para el Auditor Interno:
 * aquí no hay ningún POST, y la BD además bloquea UPDATE y DELETE.
 */
@Controller
@RequestMapping("/auditoria")
@PreAuthorize(Permisos.AUDITORIA_VER)
public class AuditoriaWebController {

    static final List<String> TABLAS = List.of("equipos", "asignaciones", "documentos", "usuarios",
            "empresas_cliente", "colaboradores");
    static final List<String> ACCIONES = List.of("INSERT", "UPDATE", "DELETE", "LOGIN", "LOGOUT");

    private final AuditoriaService auditoria;
    private final UsuarioService usuarios;

    public AuditoriaWebController(AuditoriaService auditoria, UsuarioService usuarios) {
        this.auditoria = auditoria;
        this.usuarios = usuarios;
    }

    public record Filtro(
            Integer usuario,
            String tabla,
            String accion,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            Integer pagina,
            Long detalle) {

        public Filtro {
            tabla = tabla == null || tabla.isBlank() ? null : tabla;
            accion = accion == null || accion.isBlank() ? null : accion;
            pagina = pagina == null || pagina < 1 ? 1 : pagina;
        }

        /** Misma búsqueda cambiando la página o el registro abierto en el detalle. */
        public String url(int otraPagina, Long otroDetalle) {
            return UriComponentsBuilder.fromPath("/auditoria")
                    .queryParamIfPresent("usuario", Optional.ofNullable(usuario))
                    .queryParamIfPresent("tabla", Optional.ofNullable(tabla))
                    .queryParamIfPresent("accion", Optional.ofNullable(accion))
                    .queryParamIfPresent("desde", Optional.ofNullable(desde))
                    .queryParamIfPresent("hasta", Optional.ofNullable(hasta))
                    .queryParamIfPresent("pagina", otraPagina > 1 ? Optional.of(otraPagina) : Optional.empty())
                    .queryParamIfPresent("detalle", Optional.ofNullable(otroDetalle))
                    .encode()
                    .toUriString();
        }
    }

    @GetMapping
    public String auditoria(Filtro filtro, Model model) {
        model.addAttribute("filtro", filtro);
        model.addAttribute("usuarios", usuarios.listar());
        model.addAttribute("tablas", TABLAS);
        model.addAttribute("acciones", ACCIONES);
        try {
            PaginaRespuesta<Item> resultado = auditoria.buscar(filtro.usuario(), filtro.tabla(), filtro.accion(),
                    filtro.desde(), filtro.hasta(), filtro.pagina());
            model.addAttribute("resultado", resultado);
            model.addAttribute("hayAnterior", resultado.pagina() > 1);
            model.addAttribute("haySiguiente", (long) resultado.pagina() * resultado.porPagina() < resultado.total());
            if (filtro.detalle() != null) {
                model.addAttribute("detalle", auditoria.detalle(filtro.detalle()));
            }
        } catch (NegocioException e) {
            model.addAttribute("error", e.getMessage());
        }
        return "auditoria/index";
    }
}
