package com.hols.activos.controller.api;

import com.hols.activos.config.JwtService;
import com.hols.activos.config.SecurityConfig;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.exception.ConflictoException;
import com.hols.activos.model.dto.AsignacionDTO.Creada;
import com.hols.activos.model.dto.AsignacionDTO.Devolucion;
import com.hols.activos.model.dto.AsignacionDTO.Devuelta;
import com.hols.activos.model.dto.AsignacionDTO.Registro;
import com.hols.activos.service.ActaService;
import com.hols.activos.service.ActaService.ActaPdf;
import com.hols.activos.service.AsignacionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** MockMvc: asignar, devolver y descargar el acta en PDF. */
@WebMvcTest(AsignacionController.class)
@Import({SecurityConfig.class, JwtService.class})
class AsignacionControllerTest {

    private static final String ASIGNACION = """
            {"id_equipo": 23, "id_cliente": 1, "id_colaborador": 5, "id_tecnico": 4}
            """;

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AsignacionService service;
    @MockitoBean
    private ActaService actaService;

    private static SimpleGrantedAuthority permiso(String codigo) {
        return new SimpleGrantedAuthority(codigo);
    }

    @Test
    @DisplayName("POST /asignaciones debe crear la asignación y retornar 201")
    void cuandoAsignaUnEquipo_debeRetornar201() throws Exception {
        // GIVEN
        when(service.asignar(any(Registro.class)))
                .thenReturn(new Creada(14, "ASIGNADO", "/api/v1/asignaciones/14/acta.pdf"));

        // WHEN + THEN
        mvc.perform(post("/api/v1/asignaciones").with(jwt().authorities(permiso("ASIG_CREAR")))
                        .contentType(MediaType.APPLICATION_JSON).content(ASIGNACION))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/asignaciones/14"))
                .andExpect(jsonPath("$.estado_equipo").value("ASIGNADO"));
    }

    @Test
    @DisplayName("Asignar un equipo que no está disponible debe dar 409")
    void cuandoElEquipoNoEstaDisponible_debeRetornar409() throws Exception {
        // GIVEN
        when(service.asignar(any(Registro.class))).thenThrow(new ConflictoException(
                CodigoError.EQUIPO_NO_DISPONIBLE, "El equipo EQ-000023 no está DISPONIBLE."));

        // WHEN + THEN
        mvc.perform(post("/api/v1/asignaciones").with(jwt().authorities(permiso("ASIG_CREAR")))
                        .contentType(MediaType.APPLICATION_JSON).content(ASIGNACION))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.EQUIPO_NO_DISPONIBLE));
    }

    @Test
    @DisplayName("PATCH /asignaciones/14/devolucion debe dejar el equipo en reparación")
    void cuandoDevuelveConFalla_debeRetornarElNuevoEstado() throws Exception {
        // GIVEN
        when(service.devolver(eq(14), any(Devolucion.class)))
                .thenReturn(new Devuelta(14, "EN_REPARACION", OffsetDateTime.parse("2026-11-09T10:00:00-05:00")));

        // WHEN + THEN
        mvc.perform(patch("/api/v1/asignaciones/14/devolucion").with(jwt().authorities(permiso("ASIG_DEVOLVER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"condicion\": \"EN_REPARACION\", \"observaciones\": \"pantalla rota\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado_equipo").value("EN_REPARACION"));
    }

    @Test
    @DisplayName("Debe listar asignaciones con los filtros enviados")
    void cuandoListaAbiertasDeUnCliente_debePasarLosFiltros() throws Exception {
        // GIVEN
        when(service.listar(true, 1, null)).thenReturn(List.of());

        // WHEN + THEN
        mvc.perform(get("/api/v1/asignaciones").param("activa", "true").param("cliente", "1")
                        .with(jwt().authorities(permiso("HISTORIAL_VER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size()").value(0));
        verify(service).listar(true, 1, null);
    }

    @Test
    @DisplayName("GET acta.pdf debe devolver el PDF con su nombre de archivo")
    void cuandoPideElActa_debeRetornarUnPdf() throws Exception {
        // GIVEN
        byte[] pdf = "%PDF-1.4 acta".getBytes();
        when(actaService.generar(14, false)).thenReturn(new ActaPdf("AE-2026-0014", pdf));
        when(actaService.generarDevolucion(14, true)).thenReturn(new ActaPdf("AD-2026-0014", pdf));

        // WHEN + THEN
        mvc.perform(get("/api/v1/asignaciones/14/acta.pdf").with(jwt().authorities(permiso("ACTA_GENERAR"))))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", containsString("AE-2026-0014.pdf")));
        mvc.perform(get("/api/v1/asignaciones/14/acta-devolucion.pdf").param("guardar", "true")
                        .with(jwt().authorities(permiso("ACTA_GENERAR"))))
                .andExpect(header().string("Content-Disposition", containsString("AD-2026-0014.pdf")));
    }
}
