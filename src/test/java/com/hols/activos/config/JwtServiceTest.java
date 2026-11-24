package com.hols.activos.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** OWASP A02: el sistema no arranca con una clave JWT ausente, corta o pública. */
class JwtServiceTest {

    @ParameterizedTest(name = "[{index}] clave «{0}»")
    @NullAndEmptySource
    @ValueSource(strings = {"corta", "1234567890123456789012345678901"})
    @DisplayName("A02 · Sin JWT_SECRET o con menos de 32 caracteres, no arranca")
    void cuandoLaClaveFaltaOEsCorta_debeFallar(String clave) {
        assertThatThrownBy(() -> new JwtService(clave, 30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    @DisplayName("A02 · La clave de ejemplo que estuvo en el repositorio se rechaza")
    void cuandoLaClaveEsLaDeEjemplo_debeFallar() {
        assertThatThrownBy(() -> new JwtService("cambiar-esta-clave-en-produccion-minimo-32-caracteres", 30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("pública");
    }

    @Test
    @DisplayName("A02 · Una clave propia de 32 caracteres o más sí sirve")
    void cuandoLaClaveEsPropia_debeArrancar() {
        assertThatCode(() -> new JwtService("una-clave-propia-y-larga-de-mas-de-32-caracteres", 30))
                .doesNotThrowAnyException();
    }
}
