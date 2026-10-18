package com.hols.activos.exception;

import com.google.common.base.CaseFormat;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.model.dto.ErrorRespuesta;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Convierte cualquier error en el formato único de la API
 * ({ "error": { "codigo", "mensaje", "detalle" } }). Nunca se devuelve el
 * stack trace ni el SQL al cliente; eso queda solo en el log.
 * <p>
 * Solo aplica a la API REST; las páginas web tienen su propio {@link WebExceptionHandler}.
 */
@RestControllerAdvice(basePackages = "com.hols.activos.controller.api")
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(NegocioException.class)
    public ResponseEntity<ErrorRespuesta> negocio(NegocioException e) {
        log.info("{} {}: {}", e.getStatus().value(), e.getCodigo(), e.getMessage());
        return ResponseEntity.status(e.getStatus())
                .body(ErrorRespuesta.de(e.getCodigo(), e.getMessage(), e.getDetalle()));
    }

    /** Errores que la BD detecta (triggers, UNIQUE, FK) aunque el servicio no los haya previsto. */
    @ExceptionHandler({DataAccessException.class, TransactionSystemException.class})
    public ResponseEntity<ErrorRespuesta> baseDeDatos(RuntimeException e) {
        return ErrorBaseDatos.desde(e)
                .map(this::traducir)
                .orElseGet(() -> inesperado(e));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorRespuesta> sinPermiso(AccessDeniedException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ErrorRespuesta.de(CodigoError.SIN_PERMISO, "No tiene permiso para esta operación."));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorRespuesta> noAutenticado(AuthenticationException e) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ErrorRespuesta.de(CodigoError.NO_AUTENTICADO, "Sesión no válida o vencida."));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorRespuesta> tipoIncorrecto(MethodArgumentTypeMismatchException e) {
        return ResponseEntity.badRequest().body(ErrorRespuesta.de(CodigoError.DATOS_INVALIDOS,
                "El valor '" + e.getValue() + "' no es válido para " + e.getName() + "."));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorRespuesta> inesperado(Exception e) {
        log.error("Error no controlado", e);
        return ResponseEntity.internalServerError().body(ErrorRespuesta.de(CodigoError.ERROR_INTERNO,
                "Ocurrió un error inesperado. Si persiste, comuníquese con soporte."));
    }

    /** @Valid en el body: se devuelve qué campo falló, en snake_case como en la API. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        Map<String, Object> campos = new LinkedHashMap<>();
        for (FieldError error : e.getBindingResult().getFieldErrors()) {
            campos.putIfAbsent(CaseFormat.LOWER_CAMEL.to(CaseFormat.LOWER_UNDERSCORE, error.getField()),
                    error.getDefaultMessage());
        }
        return ResponseEntity.badRequest().body(ErrorRespuesta.de(CodigoError.DATOS_INVALIDOS,
                "Revise los datos enviados.", Map.of("campos", campos)));
    }

    /** Resto de errores de Spring MVC (JSON mal formado, método no permitido, 404 de ruta...). */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception e, @Nullable Object body, HttpHeaders headers,
                                                             HttpStatusCode status, WebRequest request) {
        String codigo = status.value() == 404 ? CodigoError.NO_ENCONTRADO : CodigoError.DATOS_INVALIDOS;
        String mensaje = switch (status.value()) {
            case 400 -> "La petición no es válida. Revise el formato del JSON y los parámetros.";
            case 404 -> "Ruta no encontrada.";
            case 405 -> "Método HTTP no permitido para esta ruta.";
            case 413 -> "El archivo supera el tamaño máximo permitido (10 MB).";
            case 415 -> "Tipo de contenido no soportado.";
            default -> "No se pudo procesar la petición.";
        };
        log.debug("Petición rechazada ({}): {}", status.value(), e.getMessage());
        return ResponseEntity.status(status).headers(headers).body(ErrorRespuesta.de(codigo, mensaje));
    }

    private ResponseEntity<ErrorRespuesta> traducir(ErrorBaseDatos error) {
        log.info("BD rechazó la operación [{}] {}", error.sqlState(), error.mensaje());
        if (error.es(ErrorBaseDatos.UNICO)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorRespuesta.de(CodigoError.DUPLICADO,
                    "Ya existe un registro con esos datos.", detalleRestriccion(error)));
        }
        if (error.es(ErrorBaseDatos.LLAVE_FORANEA)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorRespuesta.de(CodigoError.REGISTRO_EN_USO,
                    "El registro está relacionado con otros datos y no se puede modificar así.",
                    detalleRestriccion(error)));
        }
        if (error.es(ErrorBaseDatos.TRIGGER)) {
            // Mensajes escritos en los triggers para el usuario final
            return ResponseEntity.unprocessableContent()
                    .body(ErrorRespuesta.de(CodigoError.REGLA_NEGOCIO, error.mensaje()));
        }
        if (error.es(ErrorBaseDatos.CHECK) || error.es(ErrorBaseDatos.NO_NULO)) {
            return ResponseEntity.unprocessableContent().body(ErrorRespuesta.de(CodigoError.DATOS_INVALIDOS,
                    "Los datos no cumplen las reglas de la base de datos.", detalleRestriccion(error)));
        }
        log.error("Error de BD no esperado [{}] {}", error.sqlState(), error.mensaje());
        return ResponseEntity.internalServerError().body(ErrorRespuesta.de(CodigoError.ERROR_INTERNO,
                "Ocurrió un error inesperado. Si persiste, comuníquese con soporte."));
    }

    private static Map<String, Object> detalleRestriccion(ErrorBaseDatos error) {
        return error.restriccion() == null ? null : Map.of("restriccion", error.restriccion());
    }
}
