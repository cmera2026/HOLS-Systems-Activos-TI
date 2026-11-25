package com.hols.activos.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Ley N.° 29733: en los logs el correo se ve enmascarado, nunca completo. */
class DatosPersonalesTest {

    @ParameterizedTest
    @CsvSource({
            "coordinador@hols.test, c***@hols.test",
            "a@b.pe, a***@b.pe",
            "'  tecnico1@hols.test ', t***@hols.test",
    })
    @DisplayName("Deja la primera letra y el dominio")
    void enmascaraElCorreo(String correo, String esperado) {
        assertThat(DatosPersonales.correo(correo)).isEqualTo(esperado);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"sin-arroba", "@hols.test", "nombre@", "a@b@c.pe"})
    @DisplayName("Si no parece un correo no muestra nada")
    void textoRaroSeOcultaEntero(String valor) {
        assertThat(DatosPersonales.correo(valor)).isEqualTo("***");
    }
}
