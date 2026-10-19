package com.hols.activos.controller.web;

import com.hols.activos.config.JwtService;
import com.hols.activos.config.SecurityConfig;
import com.hols.activos.config.UsuarioWeb;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.exception.ConflictoException;
import com.hols.activos.model.dto.ClienteDTO.Item;
import com.hols.activos.model.dto.ClienteDTO.Registro;
import com.hols.activos.service.ClienteService;
import com.hols.activos.util.FormatoVista;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ClienteWebController.class)
@Import({SecurityConfig.class, JwtService.class, FormatoVista.class})
class ClienteWebControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ClienteService clientes;

    private static UsuarioWeb usuario(String... permisos) {
        return new UsuarioWeb(2, 1, "coordinador@hols.test", "", true, "Sofía", "Medina", "COORDINADOR",
                "Coordinador de Activos", "HOLS SYSTEMS PERÚ S.A.C.", Set.of(permisos));
    }

    private static Item yaku() {
        return new Item(7, "20605123451", "Yaku Travel S.A.C.", "Rosa Quispe Mamani", "operaciones@yakutravel.test",
                "014510001", "Av. Larco 345, Miraflores", true);
    }

    @Test
    void listaLosClientes() throws Exception {
        when(clientes.listar()).thenReturn(List.of(yaku()));

        mvc.perform(get("/clientes").with(user(usuario("CLIENTE_GESTIONAR"))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Yaku Travel S.A.C.")));
    }

    @Test
    void registrarAbreLaFichaDelCliente() throws Exception {
        when(clientes.registrar(any(Registro.class))).thenReturn(yaku());

        mvc.perform(post("/clientes").with(user(usuario("CLIENTE_GESTIONAR"))).with(csrf())
                        .param("ruc", "20605123451").param("razonSocial", "Yaku Travel S.A.C."))
                .andExpect(redirectedUrl("/clientes/7"));
    }

    @Test
    void rucConFormatoInvalidoNoLlegaAlServicio() throws Exception {
        mvc.perform(post("/clientes").with(user(usuario("CLIENTE_GESTIONAR"))).with(csrf())
                        .param("ruc", "123").param("razonSocial", "X"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("cliente", "ruc"));
        verify(clientes, never()).registrar(any());
    }

    @Test
    void rucRepetidoSeMarcaEnSuCampo() throws Exception {
        when(clientes.registrar(any(Registro.class))).thenThrow(new ConflictoException(CodigoError.RUC_DUPLICADO,
                "Ya existe un cliente con el RUC 20605123451.", "ruc"));

        mvc.perform(post("/clientes").with(user(usuario("CLIENTE_GESTIONAR"))).with(csrf())
                        .param("ruc", "20605123451").param("razonSocial", "Otro"))
                .andExpect(model().attributeHasFieldErrorCode("cliente", "ruc", CodigoError.RUC_DUPLICADO));
    }

    @Test
    void sinPermisoDeClientes403() throws Exception {
        mvc.perform(get("/clientes").with(user(usuario("EQUIPO_VER", "REPORTE_VER"))))
                .andExpect(status().isForbidden());
    }
}
