package com.hols.activos.config;

import com.google.common.base.Preconditions;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * Emite y valida los JWT (HS256). El token lleva el usuario, el tenant,
 * el rol y los permisos; vence a los 30 minutos (RNF-S05).
 */
@Service
public class JwtService {

    public static final String CLAIM_EMPRESA = "id_empresa_soporte";
    public static final String CLAIM_ROL = "rol";
    public static final String CLAIM_PERMISOS = "permisos";

    private static final String EMISOR = "hols-activos";

    /** Claves que aparecieron en el repositorio o en la documentación. */
    static final Set<String> CLAVES_PUBLICAS = Set.of("cambiar-esta-clave-en-produccion-minimo-32-caracteres");

    private final SecretKey clave;
    private final int expiraMin;
    private final JwtEncoder encoder;
    private final JwtDecoder decoder;

    public JwtService(@Value("${app.jwt.secret}") String secreto,
                      @Value("${app.jwt.expira-min}") int expiraMin) {
        byte[] bytes = StringUtils.defaultString(secreto).getBytes(StandardCharsets.UTF_8);
        Preconditions.checkArgument(bytes.length >= 32,
                "Falta JWT_SECRET (mínimo 32 caracteres): defínalo en .env o como variable de entorno");
        // La clave de ejemplo que estuvo en el repositorio es pública: no sirve para firmar tokens
        Preconditions.checkArgument(!CLAVES_PUBLICAS.contains(secreto),
                "JWT_SECRET usa una clave de ejemplo pública; genere una propia");
        this.clave = new SecretKeySpec(bytes, "HmacSHA256");
        this.expiraMin = expiraMin;
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(clave));
        this.decoder = NimbusJwtDecoder.withSecretKey(clave).macAlgorithm(MacAlgorithm.HS256).build();
    }

    public String generar(Integer idUsuario, Integer idEmpresaSoporte, String rol, Collection<String> permisos) {
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(EMISOR)
                .subject(idUsuario.toString())
                .issuedAt(ahora)
                .expiresAt(ahora.plus(expiraMin, ChronoUnit.MINUTES))
                .claim(CLAIM_EMPRESA, idEmpresaSoporte)
                .claim(CLAIM_ROL, rol)
                .claim(CLAIM_PERMISOS, List.copyOf(permisos))
                .build();
        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(cabecera, claims)).getTokenValue();
    }

    public int getExpiraMin() {
        return expiraMin;
    }

    public JwtDecoder decoder() {
        return decoder;
    }
}
