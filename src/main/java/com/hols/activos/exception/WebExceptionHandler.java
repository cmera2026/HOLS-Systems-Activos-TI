package com.hols.activos.exception;

import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.ui.Model;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Errores de las páginas Thymeleaf: en vez de JSON se muestra una página
 * con el mismo diseño del sistema. Los errores de formulario (reglas de
 * negocio) los atrapa cada controller para volver a mostrar el formulario.
 */
@ControllerAdvice(basePackages = "com.hols.activos.controller.web")
public class WebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(WebExceptionHandler.class);
    private static final String VISTA = "error/pagina";

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public String noEncontrado(RecursoNoEncontradoException e, Model model, HttpServletResponse res) {
        return pagina(model, res, HttpServletResponse.SC_NOT_FOUND, "No encontrado", e.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public String parametroInvalido(Model model, HttpServletResponse res) {
        return pagina(model, res, HttpServletResponse.SC_BAD_REQUEST, "Dirección no válida",
                "Revise el enlace que abrió.");
    }

    /** Filtro con un valor imposible (fecha mal escrita, texto donde va un número): 400, no 500. */
    @ExceptionHandler(BindException.class)
    public String filtroInvalido(Model model, HttpServletResponse res) {
        return pagina(model, res, HttpServletResponse.SC_BAD_REQUEST, "Filtro no válido",
                "Revise las fechas y los valores del filtro.");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public String sinPermiso(Model model, HttpServletResponse res) {
        return pagina(model, res, HttpServletResponse.SC_FORBIDDEN, "Sin permiso",
                "Su rol no tiene acceso a esta pantalla.");
    }

    @ExceptionHandler(NegocioException.class)
    public String negocio(NegocioException e, Model model, HttpServletResponse res) {
        return pagina(model, res, e.getStatus().value(), "No se pudo completar la operación", e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public String inesperado(Exception e, Model model, HttpServletResponse res) {
        log.error("Error no controlado en una página web", e);
        return pagina(model, res, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Ocurrió un error",
                "Algo salió mal. Si persiste, comuníquese con soporte.");
    }

    private static String pagina(Model model, HttpServletResponse res, int status, String titulo, String mensaje) {
        res.setStatus(status);
        model.addAttribute("status", status);
        model.addAttribute("titulo", titulo);
        model.addAttribute("mensaje", mensaje);
        return VISTA;
    }
}
