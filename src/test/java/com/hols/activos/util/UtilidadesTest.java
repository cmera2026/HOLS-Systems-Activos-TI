package com.hols.activos.util;

import com.hols.activos.constant.EstadoEquipo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UtilidadesTest {

    @Test
    void textosLimpiaEspaciosYVacios() {
        assertNull(Textos.limpio("   "));
        assertEquals("abc", Textos.limpio("  abc "));
        assertEquals("Distribuidora Norte S.A.C.", Textos.nombre("  Distribuidora   Norte S.A.C. "));
        assertEquals("sofia@hols.test", Textos.email(" Sofia@HOLS.test "));
    }

    @Test
    void elEmailDebeTenerDominioComoExigeLaBd() {
        assertTrue(Textos.emailValido("sofia@hols.test"));
        assertFalse(Textos.emailValido("sofia@hols"));
        assertFalse(Textos.emailValido(null));
        assertTrue(Textos.emailValido("ana.perez@soporte.hols.com.pe"));
        assertFalse(Textos.emailValido("ana@hols..test"));
    }

    @Test
    void unEmailLargoYMaliciosoNoTrabaElSistema() {
        // ReDoS: con la expresión anterior este texto disparaba backtracking
        String ataque = "a@" + "b".repeat(50_000) + "@";
        long inicio = System.nanoTime();
        assertFalse(Textos.emailValido(ataque));
        assertTrue(System.nanoTime() - inicio < 1_000_000_000L, "debe responder en menos de 1 s");
    }

    @Test
    void losComodinesDeLikeSeEscapan() {
        assertEquals("%100\\%\\_eq%", Textos.patronContiene("100%_EQ"));
    }

    @Test
    void ipTomaLaPrimeraDeXForwardedFor() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-For", "190.12.34.56, 10.0.0.1");
        request.setRemoteAddr("10.0.0.1");

        assertEquals("190.12.34.56", IpCliente.de(request));
    }

    @Test
    void ipInventadaSeDescartaPorqueVaAUnaColumnaInet() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-For", "'; DROP TABLE auditoria;--");

        assertNull(IpCliente.de(request));
    }

    @ParameterizedTest
    @ValueSource(strings = {"disponible", " EN_REPARACION ", "Descartado"})
    void estadoSeReconoceSinImportarMayusculas(String codigo) {
        assertTrue(EstadoEquipo.desde(codigo).isPresent());
    }

    @Test
    void estadoDesconocidoOVacio() {
        assertEquals(Optional.empty(), EstadoEquipo.desde("PRESTADO"));
        assertEquals(Optional.empty(), EstadoEquipo.desde(null));
        assertFalse(EstadoEquipo.ASIGNADO.esValidoParaDevolucion());
    }
}
