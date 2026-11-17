package com.hols.activos.seguridad;

import com.hols.activos.Datos;
import com.hols.activos.config.JwtService;
import com.hols.activos.config.SecurityConfig;
import com.hols.activos.constant.RolCodigo;
import com.hols.activos.controller.web.LoginWebController;
import com.hols.activos.dao.EmpresaSoporteDAO;
import com.hols.activos.dao.UsuarioDAO;
import com.hols.activos.model.Usuario;
import com.hols.activos.service.AuthService;
import com.hols.activos.service.IntentosLoginService;
import com.hols.activos.service.UsuarioWebService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de seguridad del login de las páginas web (formulario de Spring
 * Security con el UsuarioWebService real). Solo se simula la BD.
 */
@WebMvcTest(LoginWebController.class)
@Import({SecurityConfig.class, JwtService.class, UsuarioWebService.class, IntentosLoginService.class})
class SeguridadWebLoginTest {

    private static final String CORREO = "coordinador@hols.test";
    private static final String CLAVE = "Hols2026*";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private IntentosLoginService intentos;

    @MockitoBean
    private UsuarioDAO usuarioDAO;
    @MockitoBean
    private EmpresaSoporteDAO empresaDAO;
    @MockitoBean
    private AuthService authService;

    @BeforeEach
    void preparar() {
        intentos.registrarExito(CORREO); // el servicio lo comparten las pruebas del mismo contexto
        Usuario usuario = Datos.usuario(Datos.COORDINADOR, RolCodigo.COORDINADOR);
        usuario.setEmail(CORREO);
        usuario.setPasswordHash(passwordEncoder.encode(CLAVE));
        when(usuarioDAO.buscarParaLogin(CORREO)).thenReturn(Optional.of(usuario));
    }

    private ResultActions entrar(String clave) throws Exception {
        return mvc.perform(post("/login").with(csrf()).param("email", CORREO).param("password", clave));
    }

    @Test
    @DisplayName("A07 · Con la clave correcta entra al panel (control de la prueba)")
    void cuandoLaClaveEsCorrecta_debeEntrar() throws Exception {
        entrar(CLAVE).andExpect(redirectedUrl("/"));
    }

    @Test
    @DisplayName("A07 · Fuerza bruta en el formulario: tras 5 fallos, la clave correcta tampoco entra")
    void cuandoHayFuerzaBruta_debeMostrarAvisoDeBloqueo() throws Exception {
        // WHEN: 5 contraseñas incorrectas
        for (int i = 1; i <= 5; i++) {
            entrar("incorrecta" + i).andExpect(redirectedUrl("/login?error"));
        }

        // THEN: con la correcta lo devuelve al login con el aviso de bloqueo
        entrar(CLAVE).andExpect(redirectedUrl("/login?bloqueado"));
    }

    @Test
    @DisplayName("A01 · Sin token CSRF el formulario de login se rechaza con 403")
    void cuandoNoEnviaCsrf_debeRechazar() throws Exception {
        mvc.perform(post("/login").param("email", CORREO).param("password", CLAVE))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("A05 · La página envía CSP: solo scripts del propio servidor, sin iframes ajenos")
    void laPaginaDeLogin_debeEnviarContentSecurityPolicy() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self'")))
                .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }
}
