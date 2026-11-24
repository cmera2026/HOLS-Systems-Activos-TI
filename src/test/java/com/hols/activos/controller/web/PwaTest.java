package com.hols.activos.controller.web;

import com.hols.activos.config.JwtService;
import com.hols.activos.config.SecurityConfig;
import com.hols.activos.service.AuthService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * PWA: el celular descarga el manifest, el service worker y la página sin
 * conexión ANTES de iniciar sesión, así que deben ser públicos y no tener datos.
 */
@WebMvcTest(LoginWebController.class)
@Import({SecurityConfig.class, JwtService.class})
class PwaTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AuthService authService;

    @Test
    @DisplayName("El manifest es público y abre la app en Escanear QR")
    void elManifestEsPublicoYAbreEnEscanear() throws Exception {
        mvc.perform(get("/manifest.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("HOLS Activos"))
                .andExpect(jsonPath("$.display").value("standalone"))
                .andExpect(jsonPath("$.start_url").value("/escanear?origen=app"))
                .andExpect(jsonPath("$.icons[?(@.purpose == 'maskable')]").exists());
    }

    @Test
    @DisplayName("El service worker es público y nunca guarda la API en el celular")
    void elServiceWorkerEsPublico() throws Exception {
        mvc.perform(get("/sw.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("caches.open")))
                .andExpect(content().string(not(containsString("\"/api"))));
    }

    @Test
    @DisplayName("La página sin conexión y los íconos se ven sin iniciar sesión")
    void laPaginaSinConexionYLosIconosSonPublicos() throws Exception {
        mvc.perform(get("/offline.html")).andExpect(status().isOk());
        mvc.perform(get("/img/app/icono-512.png")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Las páginas con datos siguen pidiendo login (la PWA no abre nada nuevo)")
    void lasPaginasConDatosSiguenProtegidas() throws Exception {
        mvc.perform(get("/escanear"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", endsWith("/login")));
    }
}
