package com.hols.activos.service;

import com.hols.activos.config.JwtService;
import com.hols.activos.config.UsuarioActual;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.dao.AuditoriaDAO;
import com.hols.activos.dao.EmpresaSoporteDAO;
import com.hols.activos.dao.SesionBdDAO;
import com.hols.activos.dao.UsuarioDAO;
import com.hols.activos.exception.CredencialesInvalidasException;
import com.hols.activos.exception.CuentaBloqueadaException;
import com.hols.activos.model.EmpresaSoporte;
import com.hols.activos.model.Usuario;
import com.hols.activos.model.dto.AuthDTO.Empresa;
import com.hols.activos.model.dto.AuthDTO.Login;
import com.hols.activos.model.dto.AuthDTO.Sesion;
import com.hols.activos.model.dto.AuthDTO.UsuarioSesion;
import com.hols.activos.util.DatosPersonales;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Login, renovación del token y logout (CU-15).
 */
@Service
@Transactional
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    // Mismo mensaje si falla el correo o la contraseña: no se revela qué correos existen
    static final String MENSAJE_CREDENCIALES = "Correo o contraseña incorrectos.";
    static final String MENSAJE_INACTIVO = "Usuario inactivo. Comuníquese con el administrador.";

    private final UsuarioDAO usuarioDAO;
    private final EmpresaSoporteDAO empresaDAO;
    private final AuditoriaDAO auditoriaDAO;
    private final SesionBdDAO sesionBd;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final ContextoOperacion contexto;
    private final IntentosLoginService intentos;

    // Hash de relleno: con un correo inexistente bcrypt igual trabaja y la
    // respuesta tarda lo mismo, así no se puede adivinar qué correos existen
    private final String hashDeRelleno;

    public AuthService(UsuarioDAO usuarioDAO, EmpresaSoporteDAO empresaDAO, AuditoriaDAO auditoriaDAO,
                       SesionBdDAO sesionBd, PasswordEncoder passwordEncoder, JwtService jwtService,
                       ContextoOperacion contexto, IntentosLoginService intentos) {
        this.usuarioDAO = usuarioDAO;
        this.empresaDAO = empresaDAO;
        this.auditoriaDAO = auditoriaDAO;
        this.sesionBd = sesionBd;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.contexto = contexto;
        this.intentos = intentos;
        // Hash de un valor al azar: nadie lo conoce, solo sirve para que un correo
        // inexistente tarde lo mismo que uno real (Sonar java:S6437: sin contraseñas en el código)
        this.hashDeRelleno = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public Sesion login(Login credenciales, String ip) {
        String email = credenciales.email().trim();
        // Bloqueado por fuerza bruta: ni se revisa la contraseña (aunque sea la correcta)
        intentos.bloqueoRestante(email).ifPresent(resta -> {
            long minutos = Math.max(1, (resta.toSeconds() + 59) / 60);
            log.warn("Login rechazado: {} sigue bloqueado {} min más (desde {})", DatosPersonales.correo(email), minutos, ip);
            throw new CuentaBloqueadaException(CodigoError.CUENTA_BLOQUEADA, mensajeBloqueo(minutos), minutos);
        });

        Usuario usuario = usuarioDAO.buscarParaLogin(email).orElse(null);
        String hash = usuario == null ? hashDeRelleno : usuario.getPasswordHash();
        boolean claveCorrecta = passwordEncoder.matches(credenciales.password(), hash);

        if (usuario == null || !claveCorrecta) {
            log.warn("Login fallido para {} desde {}", DatosPersonales.correo(email), ip);
            intentos.registrarFallo(email, ip);
            throw new CredencialesInvalidasException(CodigoError.CREDENCIALES_INVALIDAS, MENSAJE_CREDENCIALES);
        }
        intentos.registrarExito(email);
        if (!usuario.isActivo()) {
            log.warn("Login de usuario inactivo {} desde {}", usuario.getIdUsuario(), ip);
            throw new CredencialesInvalidasException(CodigoError.USUARIO_INACTIVO, MENSAJE_INACTIVO);
        }

        sesionBd.identificar(usuario.getIdUsuario(), usuario.getIdEmpresaSoporte(), ip);
        usuario.setUltimoAcceso(OffsetDateTime.now());
        auditoriaDAO.registrarAcceso(usuario.getIdEmpresaSoporte(), usuario.getIdUsuario(), "LOGIN", ip);

        log.info("Login correcto del usuario {} desde {}", usuario.getIdUsuario(), ip);
        return sesionDe(usuario);
    }

    /** GET /auth/yo: devuelve los datos frescos y un token nuevo (renovación de sesión). */
    @Transactional(readOnly = true)
    public Sesion renovar() {
        UsuarioActual actual = contexto.usuario();
        Usuario usuario = usuarioDAO.buscarConPermisos(actual.idUsuario())
                .filter(Usuario::isActivo)
                .orElseThrow(() -> new CredencialesInvalidasException(CodigoError.USUARIO_INACTIVO, MENSAJE_INACTIVO));
        return sesionDe(usuario);
    }

    /**
     * Login y logout de las páginas web. La contraseña ya la validó Spring
     * Security; aquí solo queda el registro en auditoría y el último acceso.
     */
    public void registrarAccesoWeb(Integer idUsuario, Integer idEmpresaSoporte, String accion, String ip) {
        sesionBd.identificar(idUsuario, idEmpresaSoporte, ip);
        if ("LOGIN".equals(accion)) {
            usuarioDAO.findById(idUsuario).ifPresent(u -> u.setUltimoAcceso(OffsetDateTime.now()));
        }
        auditoriaDAO.registrarAcceso(idEmpresaSoporte, idUsuario, accion, ip);
        log.info("{} web del usuario {} desde {}", accion, idUsuario, ip);
    }

    public void logout() {
        UsuarioActual actual = contexto.paraEscritura();
        auditoriaDAO.registrarAcceso(actual.idEmpresaSoporte(), actual.idUsuario(), "LOGOUT", actual.ip());
        log.info("Logout del usuario {}", actual.idUsuario());
    }

    static String mensajeBloqueo(long minutos) {
        return "Demasiados intentos fallidos. Por seguridad, intente de nuevo en " + minutos
                + (minutos == 1 ? " minuto." : " minutos.");
    }

    private Sesion sesionDe(Usuario usuario) {
        List<String> permisos = usuario.getRol().codigosDePermisos().stream().sorted().toList();
        String rol = usuario.getRol().getCodigo();
        String token = jwtService.generar(usuario.getIdUsuario(), usuario.getIdEmpresaSoporte(), rol, permisos);

        EmpresaSoporte empresa = empresaDAO.findById(usuario.getIdEmpresaSoporte()).orElseThrow();
        UsuarioSesion datos = new UsuarioSesion(usuario.getIdUsuario(), usuario.getNombres(), usuario.getApellidos(),
                usuario.getEmail(), rol, new Empresa(empresa.getIdEmpresaSoporte(), empresa.getRazonSocial()), permisos);
        return new Sesion(token, jwtService.getExpiraMin(), datos);
    }
}
