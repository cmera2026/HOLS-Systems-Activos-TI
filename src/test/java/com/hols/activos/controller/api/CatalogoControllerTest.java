package com.hols.activos.controller.api;

import com.hols.activos.config.JwtService;
import com.hols.activos.config.SecurityConfig;
import com.hols.activos.model.dto.CatalogoDTO.EstadoItem;
import com.hols.activos.model.dto.CatalogoDTO.MarcaItem;
import com.hols.activos.model.dto.CatalogoDTO.ModeloItem;
import com.hols.activos.model.dto.CatalogoDTO.TipoDocumentoItem;
import com.hols.activos.model.dto.CatalogoDTO.TipoEquipoItem;
import com.hols.activos.service.CatalogoService;
import com.hols.activos.service.SaludService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** MockMvc: catálogos (cualquier usuario con sesión) y el healthcheck público. */
@WebMvcTest({CatalogoController.class, SaludController.class})
@Import({SecurityConfig.class, JwtService.class})
class CatalogoControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CatalogoService catalogos;
    @MockitoBean
    private SaludService salud;

    @Test
    @DisplayName("GET /catalogos/marcas debe retornar las marcas")
    void cuandoPideMarcas_debeRetornar200() throws Exception {
        // GIVEN
        when(catalogos.marcas()).thenReturn(List.of(new MarcaItem((short) 1, "Dell"), new MarcaItem((short) 2, "HP")));

        // WHEN + THEN
        mvc.perform(get("/api/v1/catalogos/marcas").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size()").value(2))
                .andExpect(jsonPath("$[1].nombre").value("HP"));
    }

    @Test
    @DisplayName("GET /catalogos/modelos debe pasar los filtros de marca y tipo")
    void cuandoFiltraModelos_debeRetornarLosDelTipo() throws Exception {
        // GIVEN
        when(catalogos.modelos((short) 1, (short) 2)).thenReturn(List.of(
                new ModeloItem(7, "Latitude 5440", (short) 1, "Dell", (short) 2, "Laptop", true)));

        // WHEN + THEN
        mvc.perform(get("/api/v1/catalogos/modelos").param("marca", "1").param("tipo", "2").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Latitude 5440"))
                .andExpect(jsonPath("$[0].requiere_serie").value(true));
    }

    @Test
    @DisplayName("Debe retornar tipos de equipo, estados y tipos de documento")
    void cuandoPideLosDemasCatalogos_debeRetornar200() throws Exception {
        // GIVEN
        when(catalogos.tiposEquipo()).thenReturn(List.of(new TipoEquipoItem((short) 2, "Laptop", "COMPUTO", true)));
        when(catalogos.estados()).thenReturn(List.of(new EstadoItem((short) 1, "DISPONIBLE", "Disponible")));
        when(catalogos.tiposDocumento()).thenReturn(List.of(
                new TipoDocumentoItem((short) 1, "ACTA_ENTREGA", "Acta de entrega")));

        // WHEN + THEN
        mvc.perform(get("/api/v1/catalogos/tipos-equipo").with(jwt()))
                .andExpect(jsonPath("$[0].categoria").value("COMPUTO"));
        mvc.perform(get("/api/v1/catalogos/estados").with(jwt()))
                .andExpect(jsonPath("$[0].codigo").value("DISPONIBLE"));
        mvc.perform(get("/api/v1/catalogos/tipos-documento").with(jwt()))
                .andExpect(jsonPath("$[0].codigo").value("ACTA_ENTREGA"));
    }

    @Test
    @DisplayName("Sin sesión los catálogos deben retornar 401")
    void cuandoNoHayToken_debeRetornar401() throws Exception {
        // WHEN + THEN
        mvc.perform(get("/api/v1/catalogos/marcas"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /salud es público y responde ok si la BD está disponible")
    void cuandoLaBdEstaDisponible_debeRetornar200() throws Exception {
        // GIVEN
        when(salud.baseDeDatosDisponible()).thenReturn(true);

        // WHEN + THEN
        mvc.perform(get("/api/v1/salud"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ok"));
    }

    @Test
    @DisplayName("GET /salud debe retornar 503 si la BD no responde")
    void cuandoLaBdNoResponde_debeRetornar503() throws Exception {
        // GIVEN
        when(salud.baseDeDatosDisponible()).thenReturn(false);

        // WHEN + THEN
        mvc.perform(get("/api/v1/salud"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.bd").value("error"));
    }
}
