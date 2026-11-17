package com.hols.activos.seguridad;

import com.hols.activos.Datos;
import com.hols.activos.config.JwtService;
import com.hols.activos.config.SecurityConfig;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.constant.RolCodigo;
import com.hols.activos.controller.api.AuthController;
import com.hols.activos.controller.api.ClienteController;
import com.hols.activos.dao.AuditoriaDAO;
import com.hols.activos.dao.EmpresaSoporteDAO;
import com.hols.activos.dao.SesionBdDAO;
import com.hols.activos.dao.UsuarioDAO;
import com.hols.activos.model.Usuario;
import com.hols.activos.service.AuthService;
import com.hols.activos.service.ClienteService;
import com.hols.activos.service.ContextoOperacion;
import com.hols.activos.service.IntentosLoginService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de seguridad de la API REST (caja gris), alineadas al OWASP Top 10:2025.
 * Se usa la configuración real de Spring Security y el AuthService real con el
 * freno de fuerza bruta; solo se simula la BD.
 */
@WebMvcTest({AuthController.class, ClienteController.class})
@Import({SecurityConfig.class, JwtService.class, AuthService.class, IntentosLoginService.class})
class SeguridadApiTest {

    private static final String CORREO = "coordinador@hols.test";
    private static final String CLAVE = "Hols2026*";
    private static final String CLIENTES = "/api/v1/clientes";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private IntentosLoginService intentos;

    @Value("${app.jwt.secret}")
    private String secretoReal;

    @MockitoBean
    private UsuarioDAO usuarioDAO;
    @MockitoBean
    private EmpresaSoporteDAO empresaDAO;
    @MockitoBean
    private AuditoriaDAO auditoriaDAO;
    @MockitoBean
    private SesionBdDAO sesionBd;
    @MockitoBean
    private ContextoOperacion contexto;
    @MockitoBean
    private ClienteService clienteService;

    @BeforeEach
    void limpiarIntentos() {
        // El servicio vive en el contexto de Spring que comparten las pruebas
        intentos.registrarExito(CORREO);
    }

    private static String login(String correo, String clave) {
        return "{\"email\":\"" + correo + "\",\"password\":\"" + clave + "\"}";
    }

    private String tokenDe(JwtService emisor) {
        return emisor.generar(Datos.COORDINADOR, Datos.EMPRESA, "COORDINADOR", List.of("CLIENTE_GESTIONAR"));
    }

    // ------------------------------------------------------------ A01 Pérdida de control de acceso

    @Test
    @DisplayName("A01 · Sin token la API responde 401 en JSON y no entrega datos")
    void cuandoNoEnviaToken_debeResponder401() throws Exception {
        mvc.perform(get(CLIENTES))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.NO_AUTENTICADO));

        verify(clienteService, never()).listar();
    }

    @Test
    @DisplayName("A01 · Con token pero sin el permiso, crear un cliente responde 403")
    void cuandoNoTieneElPermiso_debeResponder403() throws Exception {
        mvc.perform(post(CLIENTES).with(jwt().authorities(new SimpleGrantedAuthority("EQUIPO_VER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ruc\":\"20601234567\",\"razon_social\":\"Intruso S.A.C.\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.SIN_PERMISO));

        verify(clienteService, never()).registrar(any());
    }

    // ------------------------------------------------------------ A07 Fallas de autenticación

    @Test
    @DisplayName("A07 · Un token firmado con otra clave (falsificado) responde 401")
    void cuandoElTokenEstaFalsificado_debeResponder401() throws Exception {
        String falso = tokenDe(new JwtService("clave-del-atacante-que-no-es-la-del-servidor", 30));

        mvc.perform(get(CLIENTES).header(HttpHeaders.AUTHORIZATION, "Bearer " + falso))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("A07 · Un token vencido responde 401 aunque la firma sea correcta")
    void cuandoElTokenEstaVencido_debeResponder401() throws Exception {
        // Firmado con la clave real del servidor, pero venció hace una hora
        Instant hace2Horas = Instant.now().minus(2, ChronoUnit.HOURS);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("hols-activos").subject(Datos.COORDINADOR.toString())
                .issuedAt(hace2Horas).expiresAt(hace2Horas.plus(1, ChronoUnit.HOURS))
                .claim(JwtService.CLAIM_PERMISOS, List.of("CLIENTE_GESTIONAR"))
                .build();
        SecretKeySpec clave = new SecretKeySpec(secretoReal.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        String vencido = new NimbusJwtEncoder(new ImmutableSecret<>(clave))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();

        mvc.perform(get(CLIENTES).header(HttpHeaders.AUTHORIZATION, "Bearer " + vencido))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("A07 · Un token válido y vigente sí entra (control de la prueba)")
    void cuandoElTokenEsValido_debeResponder200() throws Exception {
        String valido = tokenDe(new JwtService(secretoReal, 30));

        mvc.perform(get(CLIENTES).header(HttpHeaders.AUTHORIZATION, "Bearer " + valido))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("A07 · Fuerza bruta: tras 5 claves incorrectas, la correcta responde 429")
    void cuandoHayFuerzaBruta_debeBloquearElCorreo() throws Exception {
        // GIVEN: el usuario existe con la contraseña Hols2026*
        Usuario usuario = Datos.usuario(Datos.COORDINADOR, RolCodigo.COORDINADOR);
        usuario.setEmail(CORREO);
        usuario.setPasswordHash(passwordEncoder.encode(CLAVE));
        when(usuarioDAO.buscarParaLogin(CORREO)).thenReturn(Optional.of(usuario));

        // WHEN: el atacante prueba 5 contraseñas de un diccionario
        for (String intento : List.of("123456", "password", "admin123", "hols2026", "Qwerty1!")) {
            mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(login(CORREO, intento)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.codigo").value(CodigoError.CREDENCIALES_INVALIDAS));
        }

        // THEN: el 6.º intento, con la contraseña correcta, ya no entrega token
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(login(CORREO, CLAVE)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.CUENTA_BLOQUEADA))
                .andExpect(jsonPath("$.error.detalle.minutos_restantes").value(15))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    // ------------------------------------------------------------ A02 Configuración / A10 errores

    @Test
    @DisplayName("A02 · La API envía las cabeceras de seguridad en cada respuesta")
    void cadaRespuesta_debeLlevarCabecerasDeSeguridad() throws Exception {
        mvc.perform(get(CLIENTES))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")));
    }

    @Test
    @DisplayName("A10 · Un JSON malformado responde 400 sin mostrar el error interno de Java")
    void cuandoElJsonEstaRoto_noDebeMostrarDetallesInternos() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"email\":"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(not(containsString("Exception"))))
                .andExpect(content().string(not(containsString("at com.hols"))));
    }
}
