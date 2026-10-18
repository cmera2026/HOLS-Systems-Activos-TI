package com.hols.activos.controller.web;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UsuarioWebControllerTest {

    @Test
    void lasCasillasSeAgrupanPorRol() {
        Map<String, Set<String>> porRol = UsuarioWebController.agruparPorRol(List.of(
                "TECNICO:EQUIPO_VER", "TECNICO:ASIG_DEVOLVER", "AUDITOR:AUDITORIA_VER"));

        assertEquals(Set.of("EQUIPO_VER", "ASIG_DEVOLVER"), porRol.get("TECNICO"));
        assertEquals(Set.of("AUDITORIA_VER"), porRol.get("AUDITOR"));
    }

    @Test
    void valoresMalFormadosSeIgnoran() {
        assertTrue(UsuarioWebController.agruparPorRol(List.of("SIN_DOS_PUNTOS", ":EQUIPO_VER", "TECNICO:")).isEmpty());
        assertTrue(UsuarioWebController.agruparPorRol(null).isEmpty());
    }
}
