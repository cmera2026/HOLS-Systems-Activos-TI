package com.hols.activos.controller.web;

import com.hols.activos.config.JwtService;
import com.hols.activos.config.SecurityConfig;
import com.hols.activos.config.UsuarioWeb;
import com.hols.activos.model.dto.AuditoriaDTO.Cambio;
import com.hols.activos.model.dto.AuditoriaDTO.Detalle;
import com.hols.activos.model.dto.AuditoriaDTO.Item;
import com.hols.activos.model.dto.PaginaRespuesta;
import com.hols.activos.service.AuditoriaService;
import com.hols.activos.service.UsuarioService;
import com.hols.activos.util.FormatoVista;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuditoriaWebController.class)
@Import({SecurityConfig.class, JwtService.class, FormatoVista.class})
class AuditoriaWebControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AuditoriaService auditoria;
    @MockitoBean
    private UsuarioService usuarios;

    private static UsuarioWeb auditor(String... permisos) {
        return new UsuarioWeb(6, 1, "auditor@hols.test", "", true, "Patricia", "León", "AUDITOR", "Auditor interno",
                "HOLS SYSTEMS PERÚ S.A.C.", Set.of(permisos));
    }

    private static Item registro() {
        return new Item(57L, OffsetDateTime.parse("2026-09-20T17:00:00-05:00"), "Kevin Huerta", "UPDATE",
                "asignaciones", 2L, "192.168.1.34", null, null);
    }

    @Test
    void muestraLaListaYElDetalleConLosCambiosMarcados() throws Exception {
        when(auditoria.buscar(isNull(), eq("asignaciones"), isNull(), isNull(), isNull(), anyInt()))
                .thenReturn(new PaginaRespuesta<>(1, 1, 50, List.of(registro())));
        when(auditoria.detalle(57L)).thenReturn(new Detalle(registro(), List.of(
                new Cambio("fecha_devolucion", "null", "2026-09-20T17:00:00-05:00", true),
                new Cambio("id_equipo", "3", "3", false))));

        mvc.perform(get("/auditoria").param("tabla", "asignaciones").param("detalle", "57")
                        .with(user(auditor("AUDITORIA_VER"))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("192.168.1.34")))
                .andExpect(content().string(containsString("fecha_devolucion")))
                .andExpect(content().string(containsString("class=\"cambiado\"")))
                // el enlace del detalle conserva el filtro de tabla
                .andExpect(content().string(containsString("tabla=asignaciones&amp;detalle=57")));
    }

    @Test
    @DisplayName("ZAP: un filtro imposible (fecha o usuario con texto largo) da 400, no 500")
    void unFiltroInvalidoDa400() throws Exception {
        String largo = "A".repeat(2100);
        mvc.perform(get("/auditoria").param("desde", largo).with(user(auditor("AUDITORIA_VER"))))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Filtro no válido")));
        mvc.perform(get("/auditoria").param("usuario", "abc").with(user(auditor("AUDITORIA_VER"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void sinElPermisoDeAuditoria403() throws Exception {
        mvc.perform(get("/auditoria").with(user(auditor("EQUIPO_VER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void laAuditoriaNoAceptaEscrituras() throws Exception {
        mvc.perform(post("/auditoria").with(user(auditor("AUDITORIA_VER"))).with(csrf()))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().string(not(containsString("Detalle del cambio"))));
    }

    @Test
    void laUrlDelFiltroOmiteLoVacio() {
        AuditoriaWebController.Filtro filtro =
                new AuditoriaWebController.Filtro(null, " ", "LOGIN", null, null, null, null);
        assertEquals("/auditoria?accion=LOGIN&pagina=2", filtro.url(2, null));
    }
}
