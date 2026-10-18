package com.hols.activos.controller.web;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FichaEquipoWebControllerTest {

    @Test
    void desdeDisponibleSePuedeMandarAReparacionODescartar() {
        assertEquals(List.of("EN_REPARACION", "DESCARTADO"), FichaEquipoWebController.estadosDestino("DISPONIBLE"));
    }

    @Test
    void desdeReparacionSePuedeVolverADisponibleODescartar() {
        assertEquals(List.of("DISPONIBLE", "DESCARTADO"), FichaEquipoWebController.estadosDestino("EN_REPARACION"));
    }

    @Test
    void asignadoYDescartadoNoSeCambianAMano() {
        assertTrue(FichaEquipoWebController.estadosDestino("ASIGNADO").isEmpty());
        assertTrue(FichaEquipoWebController.estadosDestino("DESCARTADO").isEmpty());
    }
}
