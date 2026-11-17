package com.hols.activos.service;

import com.hols.activos.util.QrGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Qué dirección va dentro del QR: la fija (producción) o la de la red local (DHCP). */
class QrServiceTest {

    private static final UUID CODIGO = UUID.fromString("7c9e6679-7425-40de-944b-e07fc1f90ae7");

    private static QrService conBase(String urlBase) {
        return new QrService(null, new QrGenerator(), null, urlBase);
    }

    /** Simula que alguien abrió el sistema desde el celular con esa IP y puerto. */
    private static void abiertoDesde(String host, int puerto) {
        MockHttpServletRequest peticion = new MockHttpServletRequest("GET", "/equipos/1");
        peticion.setServerName(host);
        peticion.setServerPort(puerto);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(peticion));
    }

    @AfterEach
    void limpiar() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    @DisplayName("Con QR_BASE_URL fijo (producción) el QR siempre usa esa URL")
    void conUrlFija_debeUsarLaUrlConfigurada() {
        abiertoDesde("192.168.18.44", 8080);

        assertThat(conBase("https://hols-activos.up.railway.app/q/").urlDe(CODIGO))
                .isEqualTo("https://hols-activos.up.railway.app/q/" + CODIGO);
    }

    @Test
    @DisplayName("Sin QR_BASE_URL el QR usa la IP con la que se abrió el sistema")
    void sinUrlFija_debeUsarLaDireccionDeLaPeticion() {
        abiertoDesde("192.168.18.44", 8091);

        assertThat(conBase("").urlDe(CODIGO)).isEqualTo("http://192.168.18.44:8091/q/" + CODIGO);
    }

    @Test
    @DisplayName("Si cambia la IP por DHCP, el QR cambia con ella sin tocar la configuración")
    void cuandoCambiaLaIp_elQrLaSigue() {
        QrService qr = conBase("  ");

        abiertoDesde("192.168.18.44", 8080);
        String hoy = qr.urlDe(CODIGO);
        abiertoDesde("192.168.18.57", 8080);
        String manana = qr.urlDe(CODIGO);

        assertThat(hoy).startsWith("http://192.168.18.44:8080/q/");
        assertThat(manana).startsWith("http://192.168.18.57:8080/q/");
    }

    @Test
    @DisplayName("Sin QR_BASE_URL y sin petición web usa localhost")
    void sinPeticion_debeUsarLocalhost() {
        assertThat(conBase(null).urlDe(CODIGO)).isEqualTo("http://localhost:8080/q/" + CODIGO);
    }
}
