package com.hols.activos.controller.web;

import com.hols.activos.config.JwtService;
import com.hols.activos.config.SecurityConfig;
import com.hols.activos.config.UsuarioWeb;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.exception.ConflictoException;
import com.hols.activos.model.dto.EquipoDTO.Creado;
import com.hols.activos.model.dto.EquipoDTO.Registro;
import com.hols.activos.model.dto.EquipoDTO.Resumen;
import com.hols.activos.model.dto.PaginaRespuesta;
import com.hols.activos.model.dto.ReporteDTO.Disponibilidad;
import com.hols.activos.model.dto.ReporteDTO.DisponibilidadItem;
import com.hols.activos.service.CatalogoService;
import com.hols.activos.service.ClienteService;
import com.hols.activos.service.EquipoConsultaService;
import com.hols.activos.service.EquipoService;
import com.hols.activos.service.ReporteService;
import com.hols.activos.util.FormatoVista;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Prueba la Vista con la seguridad real: login obligatorio, permiso por
 * pantalla y que lo que viene de la BD se muestre escapado (th:text).
 */
@WebMvcTest(EquipoWebController.class)
@Import({SecurityConfig.class, JwtService.class, FormatoVista.class})
class EquipoWebControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private EquipoConsultaService consultas;
    @MockitoBean
    private CatalogoService catalogo;
    @MockitoBean
    private ClienteService clientes;
    @MockitoBean
    private ReporteService reportes;
    @MockitoBean
    private EquipoService equipos;

    private static UsuarioWeb usuario(String... permisos) {
        return new UsuarioWeb(2, 1, "coordinador@hols.test", "", true, "Sofía", "Medina", "COORDINADOR",
                "Coordinador de Activos", "HOLS SYSTEMS PERÚ S.A.C.", Set.of(permisos));
    }

    @BeforeEach
    void preparar() {
        when(reportes.disponibilidad()).thenReturn(new Disponibilidad(1,
                List.of(new DisponibilidadItem("DISPONIBLE", 1), new DisponibilidadItem("ASIGNADO", 0))));
        Resumen equipo = new Resumen(1, "EQ-000001", "DL5440-0001", "Laptop", "Dell", "<script>alert(1)</script>",
                "DISPONIBLE", null, null, null, true);
        when(consultas.buscar(any(), any(), any(), any(), anyInt()))
                .thenReturn(new PaginaRespuesta<>(1, 1, 50, List.of(equipo)));
    }

    @Test
    void sinSesionRedirigeAlLogin() throws Exception {
        mvc.perform(get("/equipos"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", endsWith("/login")));
    }

    @Test
    void conPermisoMuestraLaListaConLosDatosEscapados() throws Exception {
        mvc.perform(get("/equipos").with(user(usuario("EQUIPO_VER"))))
                .andExpect(status().isOk())
                .andExpect(view().name("equipos/lista"))
                .andExpect(content().string(containsString("EQ-000001")))
                .andExpect(content().string(containsString("HOLS SYSTEMS PERÚ S.A.C.")))
                .andExpect(content().string(containsString("&lt;script&gt;")))
                .andExpect(content().string(not(containsString("<script>alert(1)"))));
    }

    @Test
    void sinPermisoMuestraLaPaginaDeError403() throws Exception {
        mvc.perform(get("/equipos").with(user(usuario("AUDITORIA_VER"))))
                .andExpect(status().isForbidden())
                .andExpect(view().name("error/pagina"));
    }

    @Test
    void registrarSinModeloVuelveAlFormularioConElError() throws Exception {
        mvc.perform(post("/equipos").with(user(usuario("EQUIPO_CREAR"))).with(csrf())
                        .param("numeroSerie", "X-1"))
                .andExpect(status().isOk())
                .andExpect(view().name("equipos/formulario"))
                .andExpect(model().attributeHasFieldErrors("equipo", "idModelo"));
        verify(equipos, never()).registrar(any());
    }

    @Test
    void serieDuplicadaSeMarcaEnSuCampo() throws Exception {
        when(equipos.registrar(any(Registro.class))).thenThrow(new ConflictoException(CodigoError.SERIE_DUPLICADA,
                "Esa serie ya está registrada como EQ-000001.", "numero_serie"));

        mvc.perform(post("/equipos").with(user(usuario("EQUIPO_CREAR"))).with(csrf())
                        .param("idModelo", "1").param("numeroSerie", "DL5440-0001"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrorCode("equipo", "numeroSerie", CodigoError.SERIE_DUPLICADA))
                .andExpect(content().string(containsString("Esa serie ya está registrada como EQ-000001.")));
    }

    @Test
    void registroCorrectoRedirigeALaFichaConMensaje() throws Exception {
        when(equipos.registrar(any(Registro.class)))
                .thenReturn(new Creado(15, "EQ-000015", UUID.randomUUID(), "DISPONIBLE"));

        mvc.perform(post("/equipos").with(user(usuario("EQUIPO_CREAR"))).with(csrf())
                        .param("idModelo", "1").param("numeroSerie", "DL5440-0099")
                        .param("fechaCompra", "2026-09-25").param("costoCompra", "3899.90"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/15"))
                .andExpect(flash().attribute("exito", containsString("EQ-000015")));
    }

    @Test
    void ignoraCamposQueNoEstanEnElFormulario() throws Exception {
        when(equipos.registrar(any(Registro.class)))
                .thenReturn(new Creado(15, "EQ-000015", UUID.randomUUID(), "DISPONIBLE"));

        // "observaciones" no está en setAllowedFields: no debe llegar al servicio
        mvc.perform(post("/equipos").with(user(usuario("EQUIPO_CREAR"))).with(csrf())
                        .param("idModelo", "1").param("numeroSerie", "X-2").param("observaciones", "inyectado"))
                .andExpect(status().is3xxRedirection());
        ArgumentCaptor<Registro> registro = ArgumentCaptor.forClass(Registro.class);
        verify(equipos).registrar(registro.capture());
        assertNull(registro.getValue().observaciones());
    }

    @Test
    void sinTokenCsrfSeRechaza() throws Exception {
        mvc.perform(post("/equipos").with(user(usuario("EQUIPO_CREAR"))).param("idModelo", "1"))
                .andExpect(status().isForbidden());
        verify(equipos, never()).registrar(any());
    }

    @Test
    void elMenuSoloMuestraLasOpcionesDelRol() throws Exception {
        mvc.perform(get("/equipos").with(user(usuario("EQUIPO_VER"))))
                .andExpect(content().string(not(containsString("Usuarios y roles"))))
                .andExpect(content().string(not(containsString("Auditoría"))));
    }
}
