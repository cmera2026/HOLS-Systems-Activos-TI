package com.hols.activos.exception;

import com.hols.activos.config.JwtService;
import com.hols.activos.config.SecurityConfig;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.controller.api.ClienteController;
import com.hols.activos.model.dto.ClienteDTO.Registro;
import com.hols.activos.service.ClienteService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * El @RestControllerAdvice (GlobalExceptionHandler) convierte cada error en un
 * JSON con código y mensaje. Se prueba a través de la API de clientes.
 */
@WebMvcTest(ClienteController.class)
@Import({SecurityConfig.class, JwtService.class})
class GlobalExceptionHandlerTest {

    private static final String CLIENTE_VALIDO = """
            {"ruc": "20601234567", "razon_social": "Yaku Travel S.A.C."}
            """;

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ClienteService service;

    private static MockHttpServletRequestBuilder conPermiso(MockHttpServletRequestBuilder peticion) {
        return peticion.with(jwt().authorities(new SimpleGrantedAuthority("CLIENTE_GESTIONAR")));
    }

    private static MockHttpServletRequestBuilder registrar(String json) {
        return conPermiso(post("/api/v1/clientes")).contentType(MediaType.APPLICATION_JSON).content(json);
    }

    /** Error tal como lo manda PostgreSQL: código SQLSTATE, mensaje y restricción. */
    private static DataIntegrityViolationException errorDeBd(String sqlState, String mensaje) {
        String servidor = "SERROR\0C" + sqlState + "\0M" + mensaje + "\0nuq_cliente_ruc\0";
        return new DataIntegrityViolationException("BD", new PSQLException(new ServerErrorMessage(servidor)));
    }

    @Test
    @DisplayName("Un ID que no es número debe dar 400 explicando el valor")
    void cuandoElIdNoEsNumero_debeRetornar400() throws Exception {
        mvc.perform(conPermiso(get("/api/v1/clientes/abc")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.DATOS_INVALIDOS))
                .andExpect(jsonPath("$.error.mensaje").value("El valor 'abc' no es válido para id."));
    }

    @Test
    @DisplayName("Un JSON mal escrito debe dar 400")
    void cuandoElJsonEstaMalFormado_debeRetornar400() throws Exception {
        mvc.perform(registrar("{\"ruc\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.DATOS_INVALIDOS));
    }

    @Test
    @DisplayName("Un método HTTP que la ruta no tiene debe dar 405")
    void cuandoElMetodoNoExiste_debeRetornar405() throws Exception {
        // Hallazgo de esta prueba: como Spring no llega a elegir un controlador, el advice
        // (limitado a controller.api) no actúa y el 405 sale sin el JSON de error.
        mvc.perform(conPermiso(delete("/api/v1/clientes/1")))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    @DisplayName("Enviar texto en vez de JSON debe dar 415")
    void cuandoElContenidoNoEsJson_debeRetornar415() throws Exception {
        mvc.perform(conPermiso(post("/api/v1/clientes")).contentType(MediaType.TEXT_PLAIN).content("hola"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    @DisplayName("Un RUC repetido que detecta la BD (UNIQUE) debe dar 409 DUPLICADO")
    void cuandoLaBdDetectaUnDuplicado_debeRetornar409() throws Exception {
        // GIVEN
        when(service.registrar(any(Registro.class))).thenThrow(errorDeBd("23505", "llave duplicada"));

        // WHEN + THEN
        mvc.perform(registrar(CLIENTE_VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.DUPLICADO))
                .andExpect(jsonPath("$.error.detalle.restriccion").value("uq_cliente_ruc"));
    }

    @Test
    @DisplayName("Una llave foránea rota debe dar 409 REGISTRO_EN_USO")
    void cuandoLaBdDetectaLlaveForanea_debeRetornar409() throws Exception {
        when(service.registrar(any(Registro.class))).thenThrow(errorDeBd("23503", "llave foránea"));

        mvc.perform(registrar(CLIENTE_VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.REGISTRO_EN_USO));
    }

    @Test
    @DisplayName("El mensaje de un trigger de la BD debe llegar al usuario con 422")
    void cuandoUnTriggerRechaza_debeRetornar422ConSuMensaje() throws Exception {
        when(service.registrar(any(Registro.class)))
                .thenThrow(errorDeBd("P0001", "Un equipo nuevo no puede registrarse como ASIGNADO"));

        mvc.perform(registrar(CLIENTE_VALIDO))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.REGLA_NEGOCIO))
                .andExpect(jsonPath("$.error.mensaje").value("Un equipo nuevo no puede registrarse como ASIGNADO"));
    }

    @Test
    @DisplayName("Un CHECK de la BD debe dar 422 DATOS_INVALIDOS")
    void cuandoUnCheckRechaza_debeRetornar422() throws Exception {
        when(service.registrar(any(Registro.class))).thenThrow(errorDeBd("23514", "check"));

        mvc.perform(registrar(CLIENTE_VALIDO))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.DATOS_INVALIDOS));
    }

    @Test
    @DisplayName("Un error inesperado debe dar 500 sin mostrar detalles internos")
    void cuandoOcurreUnErrorInesperado_debeRetornar500() throws Exception {
        when(service.listar()).thenThrow(new IllegalStateException("NullPointer en algún lado"));

        mvc.perform(conPermiso(get("/api/v1/clientes")))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.ERROR_INTERNO))
                .andExpect(jsonPath("$.error.mensaje")
                        .value("Ocurrió un error inesperado. Si persiste, comuníquese con soporte."));
    }

    @Test
    @DisplayName("Un error de BD que no es de PostgreSQL también debe dar 500")
    void cuandoLaBdFallaSinCodigo_debeRetornar500() throws Exception {
        when(service.listar()).thenThrow(new DataIntegrityViolationException("sin causa"));

        mvc.perform(conPermiso(get("/api/v1/clientes")))
                .andExpect(status().isInternalServerError());
    }
}
