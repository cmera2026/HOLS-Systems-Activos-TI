package com.hols.activos.service;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EquipoConsultaServiceTest {

    @ParameterizedTest
    @CsvSource({
            "1, EQ-000001",
            "000015, EQ-000015",
            "EQ-000007, EQ-000007",
            "DL5440-0001, DL5440-0001"
    })
    void elNumeroSoloSeCompletaComoCodigoDeActivo(String escrito, String esperado) {
        assertEquals(esperado, EquipoConsultaService.codigoActivo(escrito));
    }
}
