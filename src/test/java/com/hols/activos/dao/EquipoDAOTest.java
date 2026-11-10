package com.hols.activos.dao;

import com.hols.activos.model.Equipo;
import com.hols.activos.model.EstadoEquipoEntidad;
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

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Prueba de integración: EquipoDAO contra una base de datos real (H2 en memoria).
 * Aquí sí se ejecutan las consultas SQL que arma Spring Data JPA.
 */
@DataJpaTest
@ActiveProfiles("test")
class EquipoDAOTest {

    private static final int EMPRESA = 1;
    private static final int OTRA_EMPRESA = 2;

    @Autowired
    private EquipoDAO equipoDAO;

    @Autowired
    private TestEntityManager em;

    private Modelo modelo;
    private EstadoEquipoEntidad disponible;
    private Equipo laptop;

    @BeforeEach
    void setUp() {
        // Catálogos que exige un equipo: tipo, marca, modelo y estado
        TipoEquipo tipo = new TipoEquipo();
        tipo.setNombre("Laptop");
        tipo.setCategoria("COMPUTO");
        em.persist(tipo);
        Marca marca = new Marca();
        marca.setNombre("Dell");
        em.persist(marca);
        modelo = new Modelo();
        modelo.setNombre("Latitude 5440");
        modelo.setMarca(marca);
        modelo.setTipoEquipo(tipo);
        em.persist(modelo);
        disponible = new EstadoEquipoEntidad();
        disponible.setCodigo("DISPONIBLE");
        disponible.setNombre("Disponible");
        em.persist(disponible);

        laptop = equipoDAO.saveAndFlush(equipo(EMPRESA, "DL5440-0001"));
        em.clear();
    }

    @Test
    @DisplayName("Debe guardar un equipo y encontrarlo por ID dentro de su empresa")
    void cuandoBuscaPorIdYEmpresa_debeRetornarElEquipoConSuModelo() {
        // WHEN
        Optional<Equipo> encontrado = equipoDAO.findByIdEquipoAndIdEmpresaSoporte(laptop.getIdEquipo(), EMPRESA);

        // THEN
        assertThat(encontrado).isPresent();
        assertThat(encontrado.get().getNumeroSerie()).isEqualTo("DL5440-0001");
        assertThat(encontrado.get().getModelo().getMarca().getNombre()).isEqualTo("Dell");
    }

    @Test
    @DisplayName("Otra empresa no debe poder ver el equipo (multiempresa)")
    void cuandoOtraEmpresaBuscaElEquipo_debeRetornarVacio() {
        // WHEN
        Optional<Equipo> encontrado = equipoDAO.findByIdEquipoAndIdEmpresaSoporte(laptop.getIdEquipo(), OTRA_EMPRESA);

        // THEN
        assertThat(encontrado).isEmpty();
    }

    @Test
    @DisplayName("Debe encontrar una serie ya registrada en la misma empresa")
    void cuandoLaSerieYaExiste_debeEncontrarla() {
        // WHEN
        Optional<Equipo> repetido = equipoDAO.findFirstByIdEmpresaSoporteAndNumeroSerie(EMPRESA, "DL5440-0001");

        // THEN
        assertThat(repetido).isPresent();
        assertThat(repetido.get().getIdEquipo()).isEqualTo(laptop.getIdEquipo());
    }

    @Test
    @DisplayName("La misma serie en otra empresa no cuenta como repetida")
    void cuandoLaSerieEsDeOtraEmpresa_noDebeEncontrarla() {
        // WHEN
        Optional<Equipo> repetido = equipoDAO.findFirstByIdEmpresaSoporteAndNumeroSerie(OTRA_EMPRESA, "DL5440-0001");

        // THEN
        assertThat(repetido).isEmpty();
    }

    @Test
    @DisplayName("Debe retornar el código del estado del equipo con @Query")
    void cuandoConsultaElEstado_debeRetornarSuCodigo() {
        // WHEN
        Optional<String> estado = equipoDAO.buscarCodigoEstado(laptop.getIdEquipo());

        // THEN
        assertThat(estado).contains("DISPONIBLE");
    }

    @Test
    @DisplayName("Debe listar todos los equipos guardados")
    void cuandoGuardaOtroEquipo_debeListarLosDos() {
        // GIVEN
        equipoDAO.saveAndFlush(equipo(EMPRESA, "DL5440-0002"));

        // WHEN + THEN
        assertThat(equipoDAO.findAll()).hasSize(2);
    }

    @Test
    @DisplayName("Debe eliminar el equipo correctamente")
    void cuandoEliminaElEquipo_yaNoDebeExistir() {
        // WHEN
        equipoDAO.deleteById(laptop.getIdEquipo());
        equipoDAO.flush();

        // THEN
        assertThat(equipoDAO.findById(laptop.getIdEquipo())).isEmpty();
    }

    private Equipo equipo(int empresa, String serie) {
        Equipo equipo = new Equipo();
        equipo.setIdEmpresaSoporte(empresa);
        equipo.setModelo(em.find(Modelo.class, modelo.getIdModelo()));
        equipo.setEstado(em.find(EstadoEquipoEntidad.class, disponible.getIdEstado()));
        equipo.setNumeroSerie(serie);
        equipo.setCodigoQr(UUID.randomUUID());
        equipo.setIdUsuarioRegistro(1);
        return equipo;
    }
}
