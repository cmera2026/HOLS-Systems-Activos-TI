package com.hols.activos.config;

import com.hols.activos.util.IpCliente;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Lee el usuario autenticado venga de donde venga: un JWT (API REST)
 * o la sesión del formulario de login (páginas Thymeleaf).
 */
@Component
public class SesionUsuarioJwt implements SesionUsuario {

    @Override
    public UsuarioActual actual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Object principal = auth == null ? null : auth.getPrincipal();
        if (principal instanceof Jwt jwt) {
            return new UsuarioActual(
                    Integer.valueOf(jwt.getSubject()),
                    entero(jwt.getClaim(JwtService.CLAIM_EMPRESA)),
                    jwt.getClaimAsString(JwtService.CLAIM_ROL),
                    ipDeLaPeticion());
        }
        if (principal instanceof UsuarioWeb web) {
            return new UsuarioActual(web.idUsuario(), web.idEmpresaSoporte(), web.rol(), ipDeLaPeticion());
        }
        throw new AuthenticationCredentialsNotFoundException("No hay un usuario autenticado");
    }

    private static Integer entero(Object valor) {
        return valor instanceof Number n ? n.intValue() : Integer.valueOf(String.valueOf(valor));
    }

    private static String ipDeLaPeticion() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes atributos) {
            return IpCliente.de(atributos.getRequest());
        }
        return null;
    }
}
