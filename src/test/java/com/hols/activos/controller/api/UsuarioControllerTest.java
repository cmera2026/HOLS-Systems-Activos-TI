package com.hols.activos.controller.api;

import com.hols.activos.config.JwtService;
import com.hols.activos.config.SecurityConfig;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.model.dto.UsuarioDTO.Edicion;
import com.hols.activos.model.dto.UsuarioDTO.Item;
import com.hols.activos.model.dto.UsuarioDTO.PermisoItem;
import com.hols.activos.model.dto.UsuarioDTO.Registro;
import com.hols.activos.model.dto.UsuarioDTO.RolItem;
import com.hols.activos.service.UsuarioService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** MockMvc: usuarios, roles y permisos. Solo el Administrador puede gestionarlos. */
@WebMvcTest(UsuarioController.class)
@Import({SecurityConfig.class, JwtService.class})
class UsuarioControllerTest {

    private static final Item SOFIA = new Item(2, "Sofía", "Medina", "coordinador@hols.test", "COORDINADOR",
            "Coordinador de Activos", true, null);
    private static final SimpleGrantedAuthority ADMIN = new SimpleGrantedAuthority("USUARIO_GESTIONAR");

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UsuarioService service;

    @Test
    @DisplayName("GET /usuarios debe listar sin exponer la contraseña")
    void cuandoListaUsuarios_debeRetornar200SinPassword() throws Exception {
        // GIVEN
        when(service.listar()).thenReturn(List.of(SOFIA));

        // WHEN + THEN
        mvc.perform(get("/api/v1/usuarios").with(jwt().authorities(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("coordinador@hols.test"))
                .andExpect(jsonPath("$[0].password_hash").doesNotExist());
    }

    @Test
    @DisplayName("POST /usuarios debe crear el usuario y retornar 201")
    void cuandoRegistraUsuario_debeRetornar201() throws Exception {
        // GIVEN
        when(service.registrar(any(Registro.class))).thenReturn(SOFIA);

        // WHEN + THEN
        mvc.perform(post("/api/v1/usuarios").with(jwt().authorities(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombres": "Sofía", "apellidos": "Medina", "email": "coordinador@hols.test",
                                 "password": "Hols2026*", "rol": "COORDINADOR"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/usuarios/2"));
    }

    @Test
    @DisplayName("Una contraseña de menos de 8 caracteres debe dar 400")
    void cuandoLaPasswordEsCorta_debeRetornar400() throws Exception {
        // WHEN + THEN
        mvc.perform(post("/api/v1/usuarios").with(jwt().authorities(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombres": "Sofía", "apellidos": "Medina", "email": "coordinador@hols.test",
                                 "password": "123", "rol": "COORDINADOR"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.detalle.campos.password").exists());
        verify(service, never()).registrar(any());
    }

    @Test
    @DisplayName("PATCH /usuarios/2 debe desactivar al usuario")
    void cuandoDesactivaUsuario_debeRetornarElCambio() throws Exception {
        // GIVEN
        Item inactiva = new Item(2, "Sofía", "Medina", "coordinador@hols.test", "COORDINADOR",
                "Coordinador de Activos", false, null);
        when(service.editar(eq(2), any(Edicion.class))).thenReturn(inactiva);

        // WHEN + THEN
        mvc.perform(patch("/api/v1/usuarios/2").with(jwt().authorities(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
    }

    @Test
    @DisplayName("Debe listar los roles y los permisos de un rol")
    void cuandoConsultaRoles_debeRetornarRolesYPermisos() throws Exception {
        // GIVEN
        when(service.roles()).thenReturn(List.of(new RolItem((short) 2, "COORDINADOR", "Coordinador", null)));
        when(service.permisosDeRol((short) 2)).thenReturn(List.of(
                new PermisoItem("ASIG_CREAR", "SS-02", "Registrar asignación")));

        // WHEN + THEN
        mvc.perform(get("/api/v1/roles").with(jwt().authorities(ADMIN)))
                .andExpect(jsonPath("$[0].codigo").value("COORDINADOR"));
        mvc.perform(get("/api/v1/roles/2/permisos").with(jwt().authorities(ADMIN)))
                .andExpect(jsonPath("$[0].codigo").value("ASIG_CREAR"));
    }

    @Test
    @DisplayName("Cambiar la matriz de permisos exige PERMISO_GESTIONAR")
    void cuandoAsignaPermisos_debeExigirSuPermiso() throws Exception {
        // GIVEN
        when(service.asignarPermisos((short) 2, List.of("ASIG_CREAR"))).thenReturn(List.of(
                new PermisoItem("ASIG_CREAR", "SS-02", "Registrar asignación")));
        String json = "{\"permisos\": [\"ASIG_CREAR\"]}";

        // WHEN + THEN: con el permiso correcto
        mvc.perform(put("/api/v1/roles/2/permisos")
                        .with(jwt().authorities(new SimpleGrantedAuthority("PERMISO_GESTIONAR")))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size()").value(1));
        // WHEN + THEN: solo con USUARIO_GESTIONAR no alcanza
        mvc.perform(put("/api/v1/roles/2/permisos").with(jwt().authorities(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.SIN_PERMISO));
    }
}
