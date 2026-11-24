package com.hols.activos.config;

import com.google.common.base.Splitter;
import com.hols.activos.constant.ApiRutas;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.model.dto.ErrorRespuesta;
import com.hols.activos.service.AuthService;
import com.hols.activos.service.IntentosLoginService;
import com.hols.activos.util.IpCliente;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * API stateless con JWT. Los permisos finos van con @PreAuthorize en cada
 * controller; aquí solo se decide qué rutas son públicas.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final int COSTO_BCRYPT = 10;

    // Scripts y estilos solo desde el propio servidor (nada en línea): es lo que frena un XSS.
    // Las barras de ancho variable reciben su ancho desde app.js (data-ancho), no con style="".
    private static final String CSP = "default-src 'self'; script-src 'self'; "
            + "style-src 'self' https://fonts.googleapis.com; font-src 'self' https://fonts.gstatic.com; "
            + "img-src 'self' data:; object-src 'none'; frame-ancestors 'none'; form-action 'self'";

    private static final long UN_ANIO_SEG = 31_536_000;
    private static final String PERMISOS_NAVEGADOR =
            "camera=(self), microphone=(), geolocation=(), payment=(), usb=()";

    /**
     * Actuator: health abierto (lo consulta Render para saber si la app vive),
     * el resto con usuario y clave propios que solo conoce Prometheus.
     * Sin MONITOREO_CLAVE se niega todo menos health.
     */
    @Bean
    @Order(0)
    SecurityFilterChain filtrosMonitoreo(HttpSecurity http, PasswordEncoder encoder,
                                         @Value("${app.monitoreo.usuario:prometheus}") String usuario,
                                         @Value("${app.monitoreo.clave:}") String clave) throws Exception {
        boolean conClave = !clave.isBlank();
        if (conClave) {
            DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(new InMemoryUserDetailsManager(
                    User.withUsername(usuario).password(encoder.encode(clave)).roles("MONITOREO").build()));
            proveedor.setPasswordEncoder(encoder);
            http.authenticationManager(new ProviderManager(proveedor));
        }
        http
                .securityMatcher("/actuator/**")
                .csrf(AbstractHttpConfigurer::disable) // NOSONAR solo GET de lectura, sin sesión
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(b -> {
                })
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**").permitAll();
                    if (conClave) {
                        auth.anyRequest().hasRole("MONITOREO");
                    } else {
                        auth.anyRequest().denyAll();
                    }
                });
        return http.build();
    }

    /** API REST (/api/**): JWT en la cabecera, sin sesión. La usa la app móvil o un frontend aparte. */
    @Bean
    @Order(1)
    SecurityFilterChain filtrosApi(HttpSecurity http, JsonMapper json) throws Exception {
        http
                .securityMatcher(ApiRutas.BASE + "/**")
                // Sin cookies de sesión no hay CSRF que proteger: el token va en la cabecera.
                // Revisado con SonarQube (java:S4502): solo /api/**, STATELESS y con JWT; las páginas
                // web sí tienen CSRF (SeguridadWebLoginTest: login sin token CSRF -> 403).
                .csrf(AbstractHttpConfigurer::disable) // NOSONAR API sin sesión ni cookies
                .cors(cors -> {
                })
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.POST, ApiRutas.AUTH + "/login").permitAll()
                        .requestMatchers(HttpMethod.GET, ApiRutas.SALUD).permitAll()
                        .requestMatchers("/error").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(rs -> rs
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(convertidorDePermisos()))
                        .authenticationEntryPoint((req, res, ex) ->
                                escribir(res, json, HttpServletResponse.SC_UNAUTHORIZED, CodigoError.NO_AUTENTICADO,
                                        "Sesión no válida o vencida. Vuelva a iniciar sesión.")))
                .exceptionHandling(ex -> ex
                        .accessDeniedHandler((req, res, e) ->
                                escribir(res, json, HttpServletResponse.SC_FORBIDDEN, CodigoError.SIN_PERMISO,
                                        "No tiene permiso para esta operación.")));
        return http.build();
    }

    /**
     * Páginas Thymeleaf: formulario de login, sesión (30 min, ver application.properties)
     * y CSRF activo, que Thymeleaf agrega solo en los formularios con th:action.
     */
    @Bean
    @Order(2)
    SecurityFilterChain filtrosWeb(HttpSecurity http, ObjectProvider<AuthService> authService,
                                   ObjectProvider<IntentosLoginService> intentos) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/login", "/css/**", "/js/**", "/img/**", "/favicon.svg", "/error").permitAll()
                        // PWA: el celular los descarga antes de iniciar sesión (no tienen datos)
                        .requestMatchers("/manifest.json", "/sw.js", "/offline.html").permitAll()
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .successHandler(alEntrar(authService, intentos))
                        .failureHandler(alFallar(intentos))
                        .permitAll())
                .logout(salida -> salida
                        .logoutUrl("/logout")
                        .addLogoutHandler((req, res, auth) -> {
                            if (auth != null && auth.getPrincipal() instanceof UsuarioWeb u) {
                                authService.getObject().registrarAccesoWeb(u.idUsuario(), u.idEmpresaSoporte(),
                                        "LOGOUT", IpCliente.de(req));
                            }
                        })
                        .logoutSuccessUrl("/login?salir"))
                .headers(SecurityConfig::cabecerasSeguras);
        return http.build();
    }

    /**
     * Cabeceras que el navegador obedece. HSTS solo se envía cuando la página llegó
     * por HTTPS (perfil "https" en local, o el servidor publicado): desde ahí el
     * navegador ya no acepta abrir el sistema por HTTP durante un año.
     */
    private static void cabecerasSeguras(HeadersConfigurer<HttpSecurity> h) {
        h.contentSecurityPolicy(csp -> csp.policyDirectives(CSP))
                .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(UN_ANIO_SEG))
                .referrerPolicy(r -> r.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                // La cámara solo para Escanear QR del propio sistema; nada de micrófono ni ubicación
                .permissionsPolicyHeader(p -> p.policy(PERMISOS_NAVEGADOR));
    }

    private static AuthenticationSuccessHandler alEntrar(ObjectProvider<AuthService> authService,
                                                         ObjectProvider<IntentosLoginService> intentos) {
        SavedRequestAwareAuthenticationSuccessHandler destino = new SavedRequestAwareAuthenticationSuccessHandler();
        destino.setDefaultTargetUrl("/");
        return (req, res, auth) -> {
            intentos.ifAvailable(i -> i.registrarExito(auth.getName()));
            if (auth.getPrincipal() instanceof UsuarioWeb u) {
                authService.getObject().registrarAccesoWeb(u.idUsuario(), u.idEmpresaSoporte(), "LOGIN",
                        IpCliente.de(req));
            }
            destino.onAuthenticationSuccess(req, res, auth);
        };
    }

    /** Contraseña mala: suma un intento fallido. Correo bloqueado: aviso propio en el login. */
    private static AuthenticationFailureHandler alFallar(ObjectProvider<IntentosLoginService> intentos) {
        return (req, res, ex) -> {
            String destino;
            if (esBloqueo(ex)) {
                destino = "/login?bloqueado";
            } else if (ex instanceof DisabledException) {
                destino = "/login?inactivo";
            } else {
                if (ex instanceof BadCredentialsException) {
                    intentos.ifAvailable(i -> i.registrarFallo(req.getParameter("email"), IpCliente.de(req)));
                }
                destino = "/login?error";
            }
            res.sendRedirect(req.getContextPath() + destino);
        };
    }

    // Spring envuelve lo que lanza el UserDetailsService, por eso se mira también la causa
    private static boolean esBloqueo(AuthenticationException ex) {
        return ex instanceof LockedException || ex.getCause() instanceof LockedException;
    }

    @Bean
    JwtDecoder jwtDecoder(JwtService jwtService) {
        return jwtService.decoder();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(COSTO_BCRYPT);
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${app.cors.origenes}") String origenes) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(Splitter.on(',').trimResults().omitEmptyStrings().splitToList(origenes));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setExposedHeaders(List.of("Content-Disposition"));
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration(ApiRutas.BASE + "/**", config);
        return fuente;
    }

    /**
     * Los permisos del token se usan tal cual como authorities (sin prefijo SCOPE_),
     * y se suma el rol como ROL_xxx, igual que en la sesión web (ver UsuarioWeb).
     */
    private static JwtAuthenticationConverter convertidorDePermisos() {
        JwtGrantedAuthoritiesConverter permisos = new JwtGrantedAuthoritiesConverter();
        permisos.setAuthoritiesClaimName(JwtService.CLAIM_PERMISOS);
        permisos.setAuthorityPrefix("");

        JwtAuthenticationConverter convertidor = new JwtAuthenticationConverter();
        convertidor.setJwtGrantedAuthoritiesConverter(jwt -> {
            List<GrantedAuthority> autoridades = new ArrayList<>(permisos.convert(jwt));
            String rol = jwt.getClaimAsString(JwtService.CLAIM_ROL);
            if (rol != null) {
                autoridades.add(new SimpleGrantedAuthority(UsuarioWeb.PREFIJO_ROL + rol));
            }
            return autoridades;
        });
        return convertidor;
    }

    private static void escribir(HttpServletResponse res, JsonMapper json, int status,
                                 String codigo, String mensaje) throws IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        json.writeValue(res.getOutputStream(), ErrorRespuesta.de(codigo, mensaje));
    }
}
