package com.hols.activos.service;

import com.hols.activos.Datos;
import com.hols.activos.config.JwtService;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.constant.RolCodigo;
import com.hols.activos.dao.AuditoriaDAO;
import com.hols.activos.dao.EmpresaSoporteDAO;
import com.hols.activos.dao.SesionBdDAO;
import com.hols.activos.dao.UsuarioDAO;
import com.hols.activos.exception.CredencialesInvalidasException;
import com.hols.activos.exception.CuentaBloqueadaException;
import com.hols.activos.model.EmpresaSoporte;
import com.hols.activos.model.Permiso;
import com.hols.activos.model.Usuario;
import com.hols.activos.model.dto.AuthDTO.Login;
import com.hols.activos.model.dto.AuthDTO.Sesion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String CLAVE = "Hols2026*";
    private static final String IP = "190.12.34.56";

    // bcrypt con costo bajo para que la prueba sea rápida
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final JwtService jwtService = new JwtService("clave-de-prueba-con-mas-de-32-caracteres!!", 30);

    @Mock
    private UsuarioDAO usuarioDAO;
    @Mock
    private EmpresaSoporteDAO empresaDAO;
    @Mock
    private AuditoriaDAO auditoriaDAO;
    @Mock
    private SesionBdDAO sesionBd;
    @Mock
    private ContextoOperacion contexto;

    private AuthService service;

    @BeforeEach
    void preparar() {
        service = new AuthService(usuarioDAO, empresaDAO, auditoriaDAO, sesionBd, encoder, jwtService, contexto,
                new IntentosLoginService(5, 15));
    }

    private Usuario coordinadorConPermisos() {
        Usuario usuario = Datos.usuario(Datos.COORDINADOR, RolCodigo.COORDINADOR);
        usuario.setPasswordHash(encoder.encode(CLAVE));
        for (String codigo : List.of("EQUIPO_VER", "EQUIPO_CREAR")) {
            Permiso p = new Permiso();
            p.setCodigo(codigo);
            usuario.getRol().getPermisos().add(p);
        }
        return usuario;
    }

    @Test
    void loginCorrectoDevuelveTokenConTenantYPermisos() {
        Usuario usuario = coordinadorConPermisos();
        EmpresaSoporte hols = new EmpresaSoporte();
        hols.setIdEmpresaSoporte(Datos.EMPRESA);
        hols.setRazonSocial("HOLS SYSTEMS PERÚ S.A.C.");
        when(usuarioDAO.buscarParaLogin("coordinador@hols.test")).thenReturn(Optional.of(usuario));
        when(empresaDAO.findById(Datos.EMPRESA)).thenReturn(Optional.of(hols));

        Sesion sesion = service.login(new Login(" coordinador@hols.test ", CLAVE), IP);

        Jwt jwt = jwtService.decoder().decode(sesion.token());
        assertEquals(Datos.COORDINADOR.toString(), jwt.getSubject());
        assertEquals(1L, ((Number) jwt.getClaim(JwtService.CLAIM_EMPRESA)).longValue());
        assertEquals(List.of("EQUIPO_CREAR", "EQUIPO_VER"), jwt.getClaimAsStringList(JwtService.CLAIM_PERMISOS));
        assertEquals(30, sesion.expiraEnMin());
        assertEquals("COORDINADOR", sesion.usuario().rol());
        assertNotNull(usuario.getUltimoAcceso());
        verify(sesionBd).identificar(Datos.COORDINADOR, Datos.EMPRESA, IP);
        verify(auditoriaDAO).registrarAcceso(Datos.EMPRESA, Datos.COORDINADOR, "LOGIN", IP);
    }

    @Test
    void correoInexistenteYClaveIncorrectaDanElMismoMensaje() {
        when(usuarioDAO.buscarParaLogin("nadie@hols.test")).thenReturn(Optional.empty());
        when(usuarioDAO.buscarParaLogin("coordinador@hols.test")).thenReturn(Optional.of(coordinadorConPermisos()));

        CredencialesInvalidasException sinUsuario = assertThrows(CredencialesInvalidasException.class,
                () -> service.login(new Login("nadie@hols.test", CLAVE), IP));
        CredencialesInvalidasException claveMala = assertThrows(CredencialesInvalidasException.class,
                () -> service.login(new Login("coordinador@hols.test", "otraClave1"), IP));

        assertEquals(sinUsuario.getMessage(), claveMala.getMessage());
        assertEquals(CodigoError.CREDENCIALES_INVALIDAS, sinUsuario.getCodigo());
        verify(auditoriaDAO, never()).registrarAcceso(any(), any(), anyString(), any());
    }

    @Test
    void usuarioInactivoNoEntra() {
        Usuario inactivo = coordinadorConPermisos();
        inactivo.setActivo(false);
        when(usuarioDAO.buscarParaLogin("coordinador@hols.test")).thenReturn(Optional.of(inactivo));

        CredencialesInvalidasException error = assertThrows(CredencialesInvalidasException.class,
                () -> service.login(new Login("coordinador@hols.test", CLAVE), IP));

        assertEquals(CodigoError.USUARIO_INACTIVO, error.getCodigo());
    }

    @Test
    @DisplayName("Tras 5 claves incorrectas ni la clave correcta entra: 429 CUENTA_BLOQUEADA")
    void cuandoFallaCincoVeces_niLaClaveCorrectaEntra() {
        // GIVEN: un atacante prueba 5 contraseñas al azar
        when(usuarioDAO.buscarParaLogin("coordinador@hols.test")).thenReturn(Optional.of(coordinadorConPermisos()));
        for (int i = 1; i <= 5; i++) {
            String intento = "clave" + i;
            assertThrows(CredencialesInvalidasException.class,
                    () -> service.login(new Login("coordinador@hols.test", intento), IP));
        }

        // WHEN: aunque acierte la contraseña en el 6.º intento
        CuentaBloqueadaException error = assertThrows(CuentaBloqueadaException.class,
                () -> service.login(new Login("coordinador@hols.test", CLAVE), IP));

        // THEN: queda bloqueado 15 minutos y nunca se le entrega un token
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, error.getStatus());
        assertEquals(CodigoError.CUENTA_BLOQUEADA, error.getCodigo());
        assertEquals(15L, error.getDetalle().get("minutos_restantes"));
        verify(auditoriaDAO, never()).registrarAcceso(any(), any(), anyString(), any());
    }

    @Test
    void elToStringDelLoginNoMuestraLaClave() {
        assertFalse(new Login("a@hols.test", CLAVE).toString().contains(CLAVE));
    }
}
