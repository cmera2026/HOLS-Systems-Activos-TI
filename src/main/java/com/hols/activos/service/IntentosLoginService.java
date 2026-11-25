package com.hols.activos.service;

import com.google.common.base.Ticker;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.hols.activos.util.DatosPersonales;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;
import java.util.Optional;

/**
 * Frena la fuerza bruta en el login (OWASP A07:2025): tras 5 intentos fallidos
 * seguidos con el mismo correo, ese correo queda bloqueado 15 minutos, aunque
 * después escriba la contraseña correcta.
 * <p>
 * Se cuenta por correo exista o no en la BD, así el bloqueo no revela qué
 * correos están registrados. Vive en memoria (una sola instancia del backend);
 * la caché tiene tope de tamaño para que nadie la llene con correos inventados.
 */
@Service
public class IntentosLoginService {

    private static final Logger log = LoggerFactory.getLogger(IntentosLoginService.class);
    private static final long MAX_CORREOS_EN_MEMORIA = 10_000;

    private record Registro(int fallos, long bloqueadoHastaNanos) {
    }

    private final int maxIntentos;
    private final Duration bloqueo;
    private final Ticker reloj;
    private final Cache<String, Registro> registros;

    @Autowired
    public IntentosLoginService(@Value("${app.login.max-intentos:5}") int maxIntentos,
                                @Value("${app.login.bloqueo-min:15}") int bloqueoMin) {
        this(maxIntentos, Duration.ofMinutes(bloqueoMin), Ticker.systemTicker());
    }

    /** Con un reloj propio, para que las pruebas avancen el tiempo sin esperar. */
    IntentosLoginService(int maxIntentos, Duration bloqueo, Ticker reloj) {
        this.maxIntentos = maxIntentos;
        this.bloqueo = bloqueo;
        this.reloj = reloj;
        // Si pasa el tiempo del bloqueo sin intentos nuevos, el contador se olvida solo
        this.registros = CacheBuilder.newBuilder()
                .ticker(reloj)
                .expireAfterWrite(bloqueo)
                .maximumSize(MAX_CORREOS_EN_MEMORIA)
                .build();
    }

    /** Cuánto le falta al bloqueo de ese correo; vacío si puede intentar. */
    public Optional<Duration> bloqueoRestante(String email) {
        Registro r = registros.getIfPresent(clave(email));
        if (r == null || r.bloqueadoHastaNanos() == 0) {
            return Optional.empty();
        }
        long resta = r.bloqueadoHastaNanos() - reloj.read();
        return resta > 0 ? Optional.of(Duration.ofNanos(resta)) : Optional.empty();
    }

    public void registrarFallo(String email, String ip) {
        String clave = clave(email);
        Registro previo = registros.getIfPresent(clave);
        int fallos = (previo == null ? 0 : previo.fallos()) + 1;
        if (fallos >= maxIntentos) {
            registros.put(clave, new Registro(fallos, reloj.read() + bloqueo.toNanos()));
            // El correo va enmascarado: es un dato personal (Ley N.° 29733)
            log.warn("Correo {} bloqueado {} min tras {} intentos fallidos (último desde {})",
                    DatosPersonales.correo(clave), bloqueo.toMinutes(), fallos, ip);
        } else {
            registros.put(clave, new Registro(fallos, 0));
        }
    }

    /** Un login correcto borra los fallos acumulados. */
    public void registrarExito(String email) {
        registros.invalidate(clave(email));
    }

    public int getMaxIntentos() {
        return maxIntentos;
    }

    private static String clave(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
