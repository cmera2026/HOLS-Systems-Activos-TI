package com.hols.activos.service;

import com.hols.activos.Datos;
import com.hols.activos.dao.AuditoriaDAO;
import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.exception.ReglaNegocioException;
import com.hols.activos.model.dto.AuditoriaDTO.Cambio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditoriaServiceTest {

    @Mock
    private AuditoriaDAO auditoriaDAO;
    @Mock
    private ContextoOperacion contexto;

    private AuditoriaService service;

    @BeforeEach
    void preparar() {
        service = new AuditoriaService(auditoriaDAO, contexto, JsonMapper.builder().build());
        lenient().when(contexto.empresa()).thenReturn(Datos.EMPRESA);
    }

    private static Map<String, Object> mapa(Object... claveValor) {
        Map<String, Object> mapa = new LinkedHashMap<>();
        for (int i = 0; i < claveValor.length; i += 2) {
            mapa.put((String) claveValor[i], claveValor[i + 1]);
        }
        return mapa;
    }

    @Test
    void enUnUpdateSeMarcanSoloLosCamposQueCambiaron() {
        List<Cambio> cambios = AuditoriaService.compararCampos(
                mapa("id_equipo", 3, "fecha_devolucion", null, "ubicacion", "Almacén"),
                mapa("id_equipo", 3, "fecha_devolucion", "2026-09-20T17:00:00-05:00", "ubicacion", "Almacén"));

        // El campo que cambió sale primero; los demás quedan como contexto
        assertEquals(3, cambios.size());
        assertEquals("fecha_devolucion", cambios.get(0).campo());
        assertTrue(cambios.get(0).cambio());
        assertEquals("null", cambios.get(0).antes());
        assertFalse(cambios.get(1).cambio());
        assertFalse(cambios.get(2).cambio());
    }

    @Test
    void enUnInsertNoHayAntesNiCambiosMarcados() {
        List<Cambio> cambios = AuditoriaService.compararCampos(Map.of(), mapa("id_equipo", 11, "estado", 1));

        assertEquals(2, cambios.size());
        assertTrue(cambios.stream().noneMatch(Cambio::cambio));
        assertEquals(null, cambios.get(0).antes());
        assertEquals("11", cambios.get(0).despues());
    }

    @Test
    void unRegistroDeOtraEmpresaNoExiste() {
        when(auditoriaDAO.findByIdAuditoriaAndIdEmpresaSoporte(57L, Datos.EMPRESA)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> service.detalle(57L));
    }

    @Test
    void rechazaAccionesQueNoExisten() {
        assertThrows(ReglaNegocioException.class, () -> service.buscar(null, null, "VOLAR", null, null, 1));
    }
}
