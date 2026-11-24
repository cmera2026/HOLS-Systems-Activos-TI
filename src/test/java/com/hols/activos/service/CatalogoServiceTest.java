package com.hols.activos.service;

import com.hols.activos.constant.EstadoEquipo;
import com.hols.activos.dao.EstadoEquipoDAO;
import com.hols.activos.dao.MarcaDAO;
import com.hols.activos.dao.ModeloDAO;
import com.hols.activos.dao.TipoDocumentoDAO;
import com.hols.activos.dao.TipoEquipoDAO;
import com.hols.activos.model.EstadoEquipoEntidad;
import com.hols.activos.model.Marca;
import com.hols.activos.model.Modelo;
import com.hols.activos.model.TipoEquipo;
import com.hols.activos.model.dto.CatalogoDTO.MarcaItem;
import com.hols.activos.model.dto.CatalogoDTO.ModeloItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Prueba unitaria: CatalogoService con los DAO simulados (Mockito). */
@ExtendWith(MockitoExtension.class)
class CatalogoServiceTest {

    @Mock
    private TipoEquipoDAO tipoEquipoDAO;
    @Mock
    private MarcaDAO marcaDAO;
    @Mock
    private ModeloDAO modeloDAO;
    @Mock
    private EstadoEquipoDAO estadoDAO;
    @Mock
    private TipoDocumentoDAO tipoDocumentoDAO;

    private CatalogoService service;

    @BeforeEach
    void setUp() {
        service = new CatalogoService(tipoEquipoDAO, marcaDAO, modeloDAO, estadoDAO, tipoDocumentoDAO);
    }

    @Test
    @DisplayName("Debe guardar las marcas en caché: dos consultas, una sola ida a la BD")
    void cuandoPideLasMarcasDosVeces_debeConsultarLaBdUnaSolaVez() {
        // GIVEN
        when(marcaDAO.findAllByOrderByNombre()).thenReturn(List.of(marca(1, "Dell"), marca(2, "HP")));

        // WHEN
        List<MarcaItem> primera = service.marcas();
        List<MarcaItem> segunda = service.marcas();

        // THEN
        assertThat(primera).extracting(MarcaItem::nombre).containsExactly("Dell", "HP");
        assertThat(segunda).isSameAs(primera);
        verify(marcaDAO, times(1)).findAllByOrderByNombre();
    }

    @Test
    @DisplayName("Los tipos de equipo también deben salir de la caché")
    void cuandoPideLosTipos_debeConsultarLaBdUnaSolaVez() {
        // GIVEN
        when(tipoEquipoDAO.findAllByOrderByNombre()).thenReturn(List.of(tipo("Laptop")));

        // WHEN
        service.tiposEquipo();
        service.tiposEquipo();

        // THEN
        assertThat(service.tiposEquipo()).hasSize(1);
        verify(tipoEquipoDAO, times(1)).findAllByOrderByNombre();
    }

    @Test
    @DisplayName("Los modelos no van en caché: se filtran en cada consulta")
    void cuandoPideModelosPorTipo_debeConsultarCadaVez() {
        // GIVEN
        Short idLaptop = 1;
        when(modeloDAO.buscar(null, idLaptop)).thenReturn(List.of(modelo("Latitude 5440")));

        // WHEN
        List<ModeloItem> modelos = service.modelos(null, idLaptop);
        service.modelos(null, idLaptop);

        // THEN
        assertThat(modelos).extracting(ModeloItem::nombre).containsExactly("Latitude 5440");
        verify(modeloDAO, times(2)).buscar(null, idLaptop);
    }

    @Test
    @DisplayName("Debe devolver la fila del estado pedido")
    void cuandoPideElEstadoDisponible_debeRetornarSuFila() {
        // GIVEN
        when(estadoDAO.findAllByOrderByIdEstado()).thenReturn(List.of(estado(1, "DISPONIBLE"), estado(2, "ASIGNADO")));

        // WHEN
        EstadoEquipoEntidad fila = service.estado(EstadoEquipo.DISPONIBLE);

        // THEN
        assertThat(fila.getIdEstado()).isEqualTo((short) 1);
        assertThat(service.estados()).hasSize(2);
    }

    @Test
    @DisplayName("Si falta un estado en la BD debe avisar con un error claro")
    void cuandoFaltaUnEstado_debeLanzarExcepcion() {
        // GIVEN
        when(estadoDAO.findAllByOrderByIdEstado()).thenReturn(List.of(estado(1, "DISPONIBLE")));

        // WHEN + THEN
        assertThatThrownBy(() -> service.estado(EstadoEquipo.DESCARTADO))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DESCARTADO");
    }

    private static Marca marca(int id, String nombre) {
        Marca marca = new Marca();
        marca.setIdMarca((short) id);
        marca.setNombre(nombre);
        return marca;
    }

    private static TipoEquipo tipo(String nombre) {
        TipoEquipo tipo = new TipoEquipo();
        tipo.setIdTipoEquipo((short) 1);
        tipo.setNombre(nombre);
        tipo.setCategoria("COMPUTO");
        return tipo;
    }

    private static Modelo modelo(String nombre) {
        Modelo modelo = new Modelo();
        modelo.setIdModelo(1);
        modelo.setNombre(nombre);
        modelo.setMarca(marca(1, "Dell"));
        modelo.setTipoEquipo(tipo("Laptop"));
        return modelo;
    }

    private static EstadoEquipoEntidad estado(int id, String codigo) {
        EstadoEquipoEntidad estado = new EstadoEquipoEntidad();
        estado.setIdEstado((short) id);
        estado.setCodigo(codigo);
        estado.setNombre(codigo);
        return estado;
    }
}
