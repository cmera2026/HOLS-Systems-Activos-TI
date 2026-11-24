package com.hols.activos.dao;

import com.hols.activos.model.Marca;
import com.hols.activos.model.Modelo;
import com.hols.activos.model.TipoEquipo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** Prueba de integración: las consultas @Query de ModeloDAO sobre H2. */
@DataJpaTest
@ActiveProfiles("test")
class ModeloDAOTest {

    @Autowired
    private ModeloDAO modeloDAO;

    @Autowired
    private TestEntityManager em;

    private TipoEquipo laptop;
    private Marca dell;
    private Modelo latitude;

    @BeforeEach
    void setUp() {
        laptop = tipo("Laptop");
        TipoEquipo impresora = tipo("Impresora");
        dell = marca("Dell");
        Marca hp = marca("HP");
        latitude = modelo("Latitude 5440", dell, laptop);
        modelo("ProBook 450", hp, laptop);
        modelo("LaserJet M404", hp, impresora);
        em.flush();
        em.clear();
    }

    @Test
    @DisplayName("Debe filtrar los modelos por tipo de equipo")
    void cuandoFiltraPorTipo_debeRetornarSoloEseTipo() {
        // WHEN
        List<Modelo> modelos = modeloDAO.buscar(null, laptop.getIdTipoEquipo());

        // THEN
        assertThat(modelos).hasSize(2);
        assertThat(modelos).allMatch(m -> m.getTipoEquipo().getNombre().equals("Laptop"));
    }

    @Test
    @DisplayName("Sin filtros debe listar todo ordenado por marca y nombre")
    void cuandoNoHayFiltros_debeListarTodoOrdenado() {
        // WHEN
        List<Modelo> modelos = modeloDAO.buscar(null, null);

        // THEN
        assertThat(modelos).extracting(Modelo::getNombre)
                .containsExactly("Latitude 5440", "LaserJet M404", "ProBook 450");
    }

    @Test
    @DisplayName("Debe filtrar por marca y tipo a la vez")
    void cuandoFiltraPorMarcaYTipo_debeRetornarUnModelo() {
        // WHEN
        List<Modelo> modelos = modeloDAO.buscar(dell.getIdMarca(), laptop.getIdTipoEquipo());

        // THEN
        assertThat(modelos).extracting(Modelo::getNombre).containsExactly("Latitude 5440");
    }

    @Test
    @DisplayName("Debe traer el modelo con su marca y tipo")
    void cuandoBuscaConDetalle_debeTraerMarcaYTipo() {
        // WHEN
        Optional<Modelo> modelo = modeloDAO.buscarConDetalle(latitude.getIdModelo());

        // THEN
        assertThat(modelo).isPresent();
        assertThat(modelo.get().getMarca().getNombre()).isEqualTo("Dell");
        assertThat(modelo.get().getTipoEquipo().getNombre()).isEqualTo("Laptop");
    }

    @Test
    @DisplayName("Debe retornar vacío si el modelo no existe")
    void cuandoElModeloNoExiste_debeRetornarVacio() {
        // WHEN + THEN
        assertThat(modeloDAO.buscarConDetalle(999)).isEmpty();
    }

    private TipoEquipo tipo(String nombre) {
        TipoEquipo tipo = new TipoEquipo();
        tipo.setNombre(nombre);
        tipo.setCategoria("COMPUTO");
        return em.persist(tipo);
    }

    private Marca marca(String nombre) {
        Marca marca = new Marca();
        marca.setNombre(nombre);
        return em.persist(marca);
    }

    private Modelo modelo(String nombre, Marca marca, TipoEquipo tipo) {
        Modelo modelo = new Modelo();
        modelo.setNombre(nombre);
        modelo.setMarca(marca);
        modelo.setTipoEquipo(tipo);
        return em.persist(modelo);
    }
}
