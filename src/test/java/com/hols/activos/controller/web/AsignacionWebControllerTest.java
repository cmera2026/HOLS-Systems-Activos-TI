package com.hols.activos.controller.web;

import com.hols.activos.config.JwtService;
import com.hols.activos.config.SecurityConfig;
import com.hols.activos.config.UsuarioWeb;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.exception.ConflictoException;
import com.hols.activos.model.dto.AsignacionDTO.Creada;
import com.hols.activos.model.dto.AsignacionDTO.Devolucion;
import com.hols.activos.model.dto.AsignacionDTO.Devuelta;
import com.hols.activos.model.dto.AsignacionDTO.Item;
import com.hols.activos.model.dto.AsignacionDTO.Registro;
import com.hols.activos.model.dto.PaginaRespuesta;
import com.hols.activos.service.ActaService;
import com.hols.activos.service.ActaService.ActaPdf;
import com.hols.activos.service.AsignacionService;
import com.hols.activos.service.ClienteService;
import com.hols.activos.service.EquipoConsultaService;
import com.hols.activos.service.UsuarioService;
import com.hols.activos.util.FormatoVista;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(AsignacionWebController.class)
@Import({SecurityConfig.class, JwtService.class, FormatoVista.class})
class AsignacionWebControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AsignacionService asignaciones;
    @MockitoBean
    private ActaService actas;
    @MockitoBean
    private EquipoConsultaService equipos;
    @MockitoBean
    private ClienteService clientes;
    @MockitoBean
    private UsuarioService usuarios;

    private static UsuarioWeb usuario(String... permisos) {
        return new UsuarioWeb(2, 1, "coordinador@hols.test", "", true, "Sofía", "Medina", "COORDINADOR",
                "Coordinador de Activos", "HOLS SYSTEMS PERÚ S.A.C.", Set.of(permisos));
    }

    private static Item abierta() {
        return new Item(7, 2, "EQ-000002", "ProBook 450 G10", 1, "Distribuidora Norte S.A.C.", "Pedro Salazar Vega",
                "Kevin Huerta", OffsetDateTime.now().minusDays(3), "Almacén", null, true, null, null, null);
    }

    @BeforeEach
    void preparar() {
        when(equipos.buscar(any(), any(), any(), any(), anyInt())).thenReturn(new PaginaRespuesta<>(0, 1, 50, List.of()));
    }

    @Test
    void asignarRedirigeALaFichaYGuardaElActa() throws Exception {
        when(asignaciones.asignar(any(Registro.class))).thenReturn(new Creada(7, "ASIGNADO", "/acta"));
        when(actas.generar(7, true)).thenReturn(new ActaPdf("AE-2026-0007", new byte[]{1}));

        mvc.perform(post("/asignaciones").with(user(usuario("ASIG_CREAR"))).with(csrf())
                        .param("idEquipo", "2").param("idCliente", "1").param("idTecnico", "4")
                        .param("fechaAsignacion", "2026-09-30T10:00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/2"))
                .andExpect(flash().attribute("exito", containsString("AE-2026-0007")));

        ArgumentCaptor<Registro> registro = ArgumentCaptor.forClass(Registro.class);
        verify(asignaciones).asignar(registro.capture());
        // La hora del formulario es de Lima (UTC-5)
        assertEquals(OffsetDateTime.parse("2026-09-30T10:00-05:00").toInstant(),
                registro.getValue().fechaAsignacion().toInstant());
    }

    @Test
    void faltandoDatosVuelveAlFormulario() throws Exception {
        mvc.perform(post("/asignaciones").with(user(usuario("ASIG_CREAR"))).with(csrf()).param("idEquipo", "2"))
                .andExpect(status().isOk())
                .andExpect(view().name("asignaciones/formulario"))
                .andExpect(model().attributeHasFieldErrors("asignacion", "idCliente", "idTecnico"));
        verify(asignaciones, never()).asignar(any());
    }

    @Test
    void equipoNoDisponibleSeMuestraEnElFormulario() throws Exception {
        when(asignaciones.asignar(any(Registro.class))).thenThrow(
                new ConflictoException(CodigoError.EQUIPO_NO_DISPONIBLE, "El equipo EQ-000002 no está DISPONIBLE."));

        mvc.perform(post("/asignaciones").with(user(usuario("ASIG_CREAR"))).with(csrf())
                        .param("idEquipo", "2").param("idCliente", "1").param("idTecnico", "4")
                        .param("fechaAsignacion", "2026-09-30T10:00"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasErrors("asignacion"));
        verify(actas, never()).generar(anyInt(), eq(true));
    }

    @Test
    void devolucionGuardaLaRevisionEnLasObservaciones() throws Exception {
        when(asignaciones.obtener(7)).thenReturn(abierta());
        when(asignaciones.devolver(eq(7), any(Devolucion.class)))
                .thenReturn(new Devuelta(7, "EN_REPARACION", OffsetDateTime.now()));

        mvc.perform(post("/asignaciones/7/devolucion").with(user(usuario("ASIG_DEVOLVER"))).with(csrf())
                        .param("condicion", "EN_REPARACION").param("revision", "FISICO", "ENCIENDE")
                        .param("observaciones", "Pantalla rota"))
                .andExpect(redirectedUrl("/equipos/2"))
                .andExpect(flash().attribute("exito", containsString("En reparación")));

        ArgumentCaptor<Devolucion> devolucion = ArgumentCaptor.forClass(Devolucion.class);
        verify(asignaciones).devolver(eq(7), devolucion.capture());
        assertEquals("Revisión: estado físico revisado, enciende y funciona. Pantalla rota",
                devolucion.getValue().observaciones());
    }

    @Test
    void sinPermisoDeDevolverResponde403() throws Exception {
        mvc.perform(get("/asignaciones/7/devolucion").with(user(usuario("ASIG_CREAR"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void observacionIgnoraCodigosDeRevisionDesconocidos() {
        assertNull(AsignacionWebController.observacionCompleta(List.of("INVENTADO"), "  "));
        assertEquals("Todo bien", AsignacionWebController.observacionCompleta(null, " Todo bien "));
    }
}
