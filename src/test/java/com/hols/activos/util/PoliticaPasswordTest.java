package com.hols.activos.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** OWASP A07: la contraseña de un usuario nuevo no puede ser fácil de adivinar. */
class PoliticaPasswordTest {

    private static final String CORREO = "andrea.chavez@hols.test";

    @ParameterizedTest(name = "\"{0}\" cumple")
    @ValueSource(strings = {"Hols2026*", "Activo#2026", "Laptop!Dell9", "Ñandú-2026x"})
    void aceptaContrasenasFuertes(String password) {
        assertNull(PoliticaPassword.problema(password, CORREO));
    }

    @ParameterizedTest(name = "\"{0}\" se rechaza: {1}")
    @CsvSource(delimiter = '|', value = {
            "Ab1*         | muy corta",
            "hols2026*    | sin mayúscula",
            "HOLS2026*    | sin minúscula",
            "HolsActivos* | sin número",
            "Hols20260    | sin símbolo",
            "Password1!   | de diccionario",
            "Qwerty123!   | de diccionario",
            "Andrea.chavez1! | contiene el usuario del correo"})
    void rechazaContrasenasDebiles(String password, String motivo) {
        assertFalse(PoliticaPassword.cumple(password, CORREO), motivo);
    }

    @Test
    @DisplayName("Más de 72 caracteres se rechaza: BCrypt ignoraría el resto")
    void rechazaMasDe72Caracteres() {
        assertTrue(PoliticaPassword.problema("Aa1*" + "x".repeat(70), CORREO).startsWith("Máximo"));
    }

    @Test
    void vaciaONulaSeRechaza() {
        assertFalse(PoliticaPassword.cumple(null, CORREO));
        assertFalse(PoliticaPassword.cumple("   ", CORREO));
    }
}
