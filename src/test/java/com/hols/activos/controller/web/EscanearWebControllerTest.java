package com.hols.activos.controller.web;

import com.hols.activos.config.JwtService;
import com.hols.activos.config.SecurityConfig;
import com.hols.activos.config.UsuarioWeb;
import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.model.dto.EquipoDTO.Ficha;
import com.hols.activos.service.EquipoConsultaService;
import com.hols.activos.util.FormatoVista;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EscanearWebController.class)
@Import({SecurityConfig.class, JwtService.class, FormatoVista.class})
class EscanearWebControllerTest {

    private static final UUID QR = UUID.fromString("7f3c2a9e-51d0-4b6e-9c1a-2e8d04f6b3a1");

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private EquipoConsultaService consultas;

    private static UsuarioWeb tecnico() {
        return new UsuarioWeb(4, 1, "tecnico1@hols.test", "", true, "Kevin", "Huerta", "TECNICO", "Técnico de campo",
                "HOLS SYSTEMS PERÚ S.A.C.", Set.of("EQUIPO_VER"));
    }

    @Test
    void elQrSinSesionPideLogin() throws Exception {
        mvc.perform(get("/q/" + QR))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", endsWith("/login")));
    }

    @Test
    void elQrAbreLaFichaDelEquipo() throws Exception {
        Ficha ficha = mock(Ficha.class);
        when(ficha.idEquipo()).thenReturn(1);
        when(consultas.fichaPorQr(QR)).thenReturn(ficha);

        mvc.perform(get("/q/" + QR).with(user(tecnico())))
                .andExpect(redirectedUrl("/equipos/1"));
    }

    @Test
    void unQrDeOtraEmpresaNoExiste() throws Exception {
        when(consultas.fichaPorQr(QR)).thenThrow(new RecursoNoEncontradoException("Equipo", "con QR " + QR));

        mvc.perform(get("/q/" + QR).with(user(tecnico())))
                .andExpect(status().isNotFound());
    }

    @Test
    void codigoExactoVaALaFichaYSinoAlBuscador() throws Exception {
        when(consultas.idPorCodigoOSerie("EQ-000001")).thenReturn(Optional.of(1));
        when(consultas.idPorCodigoOSerie("DL5440")).thenReturn(Optional.empty());

        mvc.perform(get("/escanear/buscar").param("codigo", "EQ-000001").with(user(tecnico())))
                .andExpect(redirectedUrl("/equipos/1"));
        mvc.perform(get("/escanear/buscar").param("codigo", "DL5440").with(user(tecnico())))
                .andExpect(redirectedUrl("/equipos?q=DL5440"))
                .andExpect(flash().attributeExists("error"));
    }
}
