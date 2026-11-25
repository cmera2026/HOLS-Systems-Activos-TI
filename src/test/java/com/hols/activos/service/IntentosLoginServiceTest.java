package com.hols.activos.service;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.google.common.base.Ticker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Prueba unitaria del freno a la fuerza bruta (OWASP A07:2025).
 * Usa un reloj falso: así "pasan" 15 minutos sin esperar.
 */
class IntentosLoginServiceTest {

    private static final String CORREO = "coordinador@hols.test";
    private static final String IP = "190.12.34.56";

    /** Reloj que solo avanza cuando la prueba lo pide. */
    private static final class RelojFalso extends Ticker {
        private final AtomicLong nanos = new AtomicLong();

        @Override
        public long read() {
            return nanos.get();
        }

        void avanzar(Duration d) {
            nanos.addAndGet(d.toNanos());
        }
    }

    private RelojFalso reloj;
    private IntentosLoginService intentos;

    @BeforeEach
    void preparar() {
        reloj = new RelojFalso();
        intentos = new IntentosLoginService(5, Duration.ofMinutes(15), reloj);
    }

    private void fallar(int veces) {
        for (int i = 0; i < veces; i++) {
            intentos.registrarFallo(CORREO, IP);
        }
    }

    @Test
    @DisplayName("Con 4 intentos fallidos todavía puede intentar")
    void cuandoFallaCuatroVeces_noDebeBloquear() {
        // WHEN
        fallar(4);

        // THEN
        assertThat(intentos.bloqueoRestante(CORREO)).isEmpty();
    }

    @Test
    @DisplayName("Al 5.º intento fallido debe bloquear el correo 15 minutos")
    void cuandoFallaCincoVeces_debeBloquearQuinceMinutos() {
        // WHEN
        fallar(5);

        // THEN
        assertThat(intentos.bloqueoRestante(CORREO)).hasValue(Duration.ofMinutes(15));
    }

    @Test
    @DisplayName("Pasados los 15 minutos el correo se desbloquea solo")
    void cuandoPasaElTiempoDelBloqueo_debeDesbloquear() {
        // GIVEN
        fallar(5);

        // WHEN
        reloj.avanzar(Duration.ofMinutes(14));
        boolean bloqueadoAlMinuto14 = intentos.bloqueoRestante(CORREO).isPresent();
        reloj.avanzar(Duration.ofMinutes(1));

        // THEN
        assertThat(bloqueadoAlMinuto14).isTrue();
        assertThat(intentos.bloqueoRestante(CORREO)).isEmpty();
    }

    @Test
    @DisplayName("Un login correcto debe borrar los intentos fallidos acumulados")
    void cuandoEntraBien_debeReiniciarElContador() {
        // GIVEN
        fallar(4);

        // WHEN
        intentos.registrarExito(CORREO);
        fallar(4);

        // THEN: 4 + 4 no suma 5 porque el éxito reinició la cuenta
        assertThat(intentos.bloqueoRestante(CORREO)).isEmpty();
    }

    @Test
    @DisplayName("Cambiar mayúsculas o poner espacios no evita el bloqueo")
    void cuandoCambiaMayusculas_debeSeguirBloqueado() {
        // GIVEN
        fallar(5);

        // THEN
        assertThat(intentos.bloqueoRestante("  COORDINADOR@Hols.Test ")).isPresent();
    }

    @Test
    @DisplayName("El bloqueo de un correo no afecta a los demás usuarios")
    void cuandoSeBloqueaUnCorreo_losDemasSiguenEntrando() {
        // GIVEN
        fallar(5);

        // THEN
        assertThat(intentos.bloqueoRestante("gerente@hols.test")).isEmpty();
    }

    @Test
    @DisplayName("El aviso de bloqueo del log no muestra el correo completo (Ley N.° 29733)")
    void cuandoSeBloquea_elLogEnmascaraElCorreo() {
        // GIVEN: se escucha lo que escribe el servicio en el log
        Logger logger = (Logger) LoggerFactory.getLogger(IntentosLoginService.class);
        ListAppender<ILoggingEvent> eventos = new ListAppender<>();
        eventos.start();
        logger.addAppender(eventos);
        try {
            // WHEN
            fallar(5);

            // THEN
            assertThat(eventos.list).hasSize(1);
            String mensaje = eventos.list.get(0).getFormattedMessage();
            assertThat(mensaje).contains("c***@hols.test").doesNotContain(CORREO);
        } finally {
            logger.detachAppender(eventos);
        }
    }
}
