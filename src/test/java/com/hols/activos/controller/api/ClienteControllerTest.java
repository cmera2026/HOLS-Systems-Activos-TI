package com.hols.activos.controller.api;

import com.hols.activos.config.JwtService;
import com.hols.activos.config.SecurityConfig;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.model.dto.ClienteDTO.ColaboradorItem;
import com.hols.activos.model.dto.ClienteDTO.ColaboradorRegistro;
import com.hols.activos.model.dto.ClienteDTO.Edicion;
import com.hols.activos.model.dto.ClienteDTO.Item;
import com.hols.activos.model.dto.ClienteDTO.Registro;
import com.hols.activos.service.ClienteService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Prueba del controlador REST /api/v1/clientes con MockMvc: peticiones HTTP
 * simuladas, sin levantar el servidor, con el servicio simulado (@MockitoBean).
 */
@WebMvcTest(ClienteController.class)
@Import({SecurityConfig.class, JwtService.class})
class ClienteControllerTest {

    private static final Item YAKU = new Item(1, "20601234567", "Yaku Travel S.A.C.", "Rosa Quispe",
            "rquispe@yaku.pe", "987654321", "Av. Larco 123", true);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ClienteService service;

    private static SimpleGrantedAuthority permiso(String codigo) {
        return new SimpleGrantedAuthority(codigo);
    }

    @Test
    @DisplayName("GET /clientes debe retornar 200 con la lista en JSON")
    void cuandoListaClientes_debeRetornar200ConLaLista() throws Exception {
        // GIVEN
        when(service.listar()).thenReturn(List.of(YAKU));

        // WHEN + THEN
        mvc.perform(get("/api/v1/clientes").with(jwt().authorities(permiso("CLIENTE_GESTIONAR"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size()").value(1))
                .andExpect(jsonPath("$[0].razon_social").value("Yaku Travel S.A.C."))
                .andExpect(jsonPath("$[0].ruc").value("20601234567"));
    }

    @Test
    @DisplayName("GET /clientes/1 debe retornar el cliente con ID 1")
    void cuandoBuscaClienteExistente_debeRetornar200() throws Exception {
        // GIVEN
        when(service.obtener(1)).thenReturn(YAKU);

        // WHEN + THEN
        mvc.perform(get("/api/v1/clientes/1").with(jwt().authorities(permiso("EQUIPO_VER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id_cliente").value(1))
                .andExpect(jsonPath("$.activo").value(true));
    }

    @Test
    @DisplayName("GET /clientes/99 debe retornar 404 con el mensaje de error en JSON")
    void cuandoElClienteNoExiste_debeRetornar404ConJsonDeError() throws Exception {
        // GIVEN: el servicio avisa que no existe; @RestControllerAdvice lo convierte en JSON
        when(service.obtener(99)).thenThrow(new RecursoNoEncontradoException("Cliente", 99));

        // WHEN + THEN
        mvc.perform(get("/api/v1/clientes/99").with(jwt().authorities(permiso("CLIENTE_GESTIONAR"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.NO_ENCONTRADO))
                .andExpect(jsonPath("$.error.mensaje").value("Cliente 99 no encontrado."));
    }

    @Test
    @DisplayName("POST /clientes debe crear el cliente y retornar 201 con su dirección")
    void cuandoRegistraCliente_debeRetornar201() throws Exception {
        // GIVEN
        when(service.registrar(any(Registro.class))).thenReturn(YAKU);

        // WHEN + THEN
        mvc.perform(post("/api/v1/clientes")
                        .with(jwt().authorities(permiso("CLIENTE_GESTIONAR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ruc": "20601234567", "razon_social": "Yaku Travel S.A.C."}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/clientes/1"))
                .andExpect(jsonPath("$.razon_social").value("Yaku Travel S.A.C."));
    }

    @Test
    @DisplayName("POST /clientes con RUC inválido debe retornar 400 indicando el campo")
    void cuandoElRucEsInvalido_debeRetornar400SinLlamarAlServicio() throws Exception {
        // WHEN + THEN
        mvc.perform(post("/api/v1/clientes")
                        .with(jwt().authorities(permiso("CLIENTE_GESTIONAR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ruc": "123", "razon_social": "Yaku Travel S.A.C."}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.DATOS_INVALIDOS))
                .andExpect(jsonPath("$.error.detalle.campos.ruc").exists());
        verify(service, never()).registrar(any());
    }

    @Test
    @DisplayName("PATCH /clientes/1 debe retornar el cliente actualizado")
    void cuandoEditaCliente_debeRetornarLosNuevosValores() throws Exception {
        // GIVEN
        Item editado = new Item(1, "20601234567", "Yaku Travel Perú S.A.C.", null, null, null, null, true);
        when(service.editar(eq(1), any(Edicion.class))).thenReturn(editado);

        // WHEN + THEN
        mvc.perform(patch("/api/v1/clientes/1")
                        .with(jwt().authorities(permiso("CLIENTE_GESTIONAR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"razon_social": "Yaku Travel Perú S.A.C."}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.razon_social").value("Yaku Travel Perú S.A.C."));
    }

    @Test
    @DisplayName("Sin el permiso CLIENTE_GESTIONAR no se puede registrar (403)")
    void cuandoNoTienePermiso_debeRetornar403() throws Exception {
        // WHEN + THEN
        mvc.perform(post("/api/v1/clientes")
                        .with(jwt().authorities(permiso("EQUIPO_VER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ruc": "20601234567", "razon_social": "Yaku Travel S.A.C."}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.SIN_PERMISO));
        verify(service, never()).registrar(any());
    }

    @Test
    @DisplayName("Debe listar y registrar colaboradores de un cliente")
    void cuandoGestionaColaboradores_debeResponderListaY201() throws Exception {
        // GIVEN
        ColaboradorItem ana = new ColaboradorItem(5, 1, "45678912", "Ana", "Torres", "Analista", "Ventas",
                "atorres@yaku.pe", true);
        when(service.colaboradores(1)).thenReturn(List.of(ana));
        when(service.registrarColaborador(eq(1), any(ColaboradorRegistro.class))).thenReturn(ana);

        // WHEN + THEN
        mvc.perform(get("/api/v1/clientes/1/colaboradores").with(jwt().authorities(permiso("ASIG_CREAR"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].numero_documento").value("45678912"));
        mvc.perform(post("/api/v1/clientes/1/colaboradores")
                        .with(jwt().authorities(permiso("CLIENTE_GESTIONAR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"numero_documento": "45678912", "nombres": "Ana", "apellidos": "Torres"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id_colaborador").value(5));
    }
}
