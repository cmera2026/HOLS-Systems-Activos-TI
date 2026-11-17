package com.hols.activos.service;

import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.exception.ReglaNegocioException;
import com.hols.activos.model.EmpresaCliente;
import com.hols.activos.model.Equipo;
import com.hols.activos.model.EstadoEquipoEntidad;
import com.hols.activos.model.Marca;
import com.hols.activos.model.Modelo;
import com.hols.activos.model.TipoEquipo;
import com.hols.activos.model.dto.EquipoDTO.Ficha;
import com.hols.activos.model.dto.EquipoDTO.Resumen;
import com.hols.activos.model.dto.PaginaRespuesta;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * Prueba de integración Servicio + DAO: EquipoConsultaService con los DAO reales
 * sobre H2. Solo se simula quién inició sesión (ContextoOperacion).
 * En H2 la vista v_inventario_equipos es una tabla: aquí se llena a mano.
 */
@DataJpaTest
@ActiveProfiles("test")
@Import(EquipoConsultaService.class)
class EquipoConsultaServiceIntegracionTest {

    private static final int EMPRESA = 1;
    private static final int OTRA_EMPRESA = 2;

    @Autowired
    private EquipoConsultaService service;

    @Autowired
    private TestEntityManager em;

    @MockitoBean
    private ContextoOperacion contexto;

    private TipoEquipo laptop;
    private EmpresaCliente yaku;
    private Equipo dell;
    private Equipo impresora;
    private Equipo deOtraEmpresa;

    @BeforeEach
    void setUp() {
        // GIVEN: la coordinadora es de la empresa 1
        when(contexto.empresa()).thenReturn(EMPRESA);

        laptop = tipo("Laptop", "COMPUTO");
        TipoEquipo tipoImpresora = tipo("Impresora", "IMPRESION");
        Modelo latitude = modelo("Latitude 5440", marca("Dell"), laptop);
        Modelo laserJet = modelo("LaserJet M404", marca("HP"), tipoImpresora);
        EstadoEquipoEntidad disponible = estado("DISPONIBLE");
        EstadoEquipoEntidad asignado = estado("ASIGNADO");
        yaku = new EmpresaCliente();
        yaku.setIdEmpresaSoporte(EMPRESA);
        yaku.setRuc("20601234567");
        yaku.setRazonSocial("Yaku Travel S.A.C.");
        em.persist(yaku);

        dell = equipo(EMPRESA, latitude, asignado, "DL5440-0001", yaku);
        impresora = equipo(EMPRESA, laserJet, disponible, "HP-M404-0002", null);
        deOtraEmpresa = equipo(OTRA_EMPRESA, latitude, disponible, "DL5440-0003", null);
        em.flush();
        enVista(dell, "Laptop", "COMPUTO", "Dell", "Latitude 5440", "ASIGNADO", "Yaku Travel S.A.C.");
        enVista(impresora, "Impresora", "IMPRESION", "HP", "LaserJet M404", "DISPONIBLE", null);
        enVista(deOtraEmpresa, "Laptop", "COMPUTO", "Dell", "Latitude 5440", "DISPONIBLE", null);
        em.clear();
    }

    @Test
    @DisplayName("Sin filtros debe listar solo los equipos de la propia empresa")
    void cuandoBuscaSinFiltros_debeListarSoloLosDeSuEmpresa() {
        // WHEN
        PaginaRespuesta<Resumen> pagina = service.buscar(null, null, null, null, 1);

        // THEN
        assertThat(pagina.total()).isEqualTo(2);
        assertThat(pagina.datos()).extracting(Resumen::numeroSerie)
                .containsExactly("DL5440-0001", "HP-M404-0002");
    }

    @Test
    @DisplayName("El buscador debe encontrar por serie sin importar mayúsculas")
    void cuandoBuscaPorTexto_debeEncontrarPorSerie() {
        // WHEN
        PaginaRespuesta<Resumen> pagina = service.buscar("hp-m404", null, null, null, 1);

        // THEN
        assertThat(pagina.datos()).extracting(Resumen::modelo).containsExactly("LaserJet M404");
    }

    @Test
    @DisplayName("Debe filtrar por estado, tipo y cliente propietario")
    void cuandoCombinaFiltros_debeRetornarSoloElQueCumpleTodos() {
        // WHEN
        PaginaRespuesta<Resumen> asignados = service.buscar(null, "asignado", null, null, 1);
        PaginaRespuesta<Resumen> laptops = service.buscar(null, null, laptop.getIdTipoEquipo(), null, 1);
        PaginaRespuesta<Resumen> deYaku = service.buscar(null, null, null, yaku.getIdCliente(), 1);

        // THEN
        assertThat(asignados.datos()).extracting(Resumen::idEquipo).containsExactly(dell.getIdEquipo());
        assertThat(laptops.datos()).extracting(Resumen::idEquipo).containsExactly(dell.getIdEquipo());
        assertThat(deYaku.datos()).extracting(Resumen::clientePropietario).containsExactly("Yaku Travel S.A.C.");
    }

    @Test
    @DisplayName("A05 · Inyección SQL en el buscador: ' OR '1'='1 no trae equipos de más")
    void cuandoBuscaConInyeccionSql_noDebeTraerDatosDeMas() {
        // WHEN: el clásico ataque que en un SQL concatenado devolvería todas las filas
        PaginaRespuesta<Resumen> or = service.buscar("' OR '1'='1", null, null, null, 1);
        PaginaRespuesta<Resumen> comentario = service.buscar("x' OR 1=1 --", null, null, null, 1);
        PaginaRespuesta<Resumen> drop = service.buscar("'; DROP TABLE equipo; --", null, null, null, 1);

        // THEN: se buscó como texto literal: ningún equipo coincide y la tabla sigue intacta
        assertThat(or.total()).isZero();
        assertThat(comentario.total()).isZero();
        assertThat(drop.total()).isZero();
        assertThat(service.buscar(null, null, null, null, 1).total()).isEqualTo(2);
    }

    @Test
    @DisplayName("Un estado que no existe debe dar error de datos inválidos")
    void cuandoElEstadoNoExiste_debeLanzarExcepcion() {
        // WHEN + THEN
        assertThatThrownBy(() -> service.buscar(null, "PERDIDO", null, null, 1))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("PERDIDO");
    }

    @Test
    @DisplayName("La ficha debe juntar la vista con los datos del equipo")
    void cuandoAbreLaFicha_debeRetornarSusDatos() {
        // WHEN
        Ficha ficha = service.ficha(dell.getIdEquipo());

        // THEN
        assertThat(ficha.codigoActivo()).isEqualTo(codigo(dell));
        assertThat(ficha.marca()).isEqualTo("Dell");
        assertThat(ficha.idClientePropietario()).isEqualTo(yaku.getIdCliente());
    }

    @Test
    @DisplayName("La ficha de un equipo de otra empresa no debe existir")
    void cuandoElEquipoEsDeOtraEmpresa_debeLanzarNoEncontrado() {
        // WHEN + THEN
        assertThatThrownBy(() -> service.ficha(deOtraEmpresa.getIdEquipo()))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("Al escanear el QR debe abrir la ficha correcta")
    void cuandoEscaneaElQr_debeRetornarLaFicha() {
        // WHEN
        Ficha ficha = service.fichaPorQr(impresora.getCodigoQr());

        // THEN
        assertThat(ficha.idEquipo()).isEqualTo(impresora.getIdEquipo());
    }

    @Test
    @DisplayName("Un QR que no es de la empresa no debe abrir nada")
    void cuandoElQrNoExiste_debeLanzarNoEncontrado() {
        // WHEN + THEN
        assertThatThrownBy(() -> service.fichaPorQr(UUID.randomUUID()))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("Si el QR no se lee, debe encontrar el equipo por su número o su serie")
    void cuandoEscribeElCodigoOLaSerie_debeEncontrarElEquipo() {
        // WHEN + THEN: "23" se completa a EQ-000023, igual que el trigger de la BD
        assertThat(service.idPorCodigoOSerie(String.valueOf(dell.getIdEquipo()))).contains(dell.getIdEquipo());
        assertThat(service.idPorCodigoOSerie("hp-m404-0002")).contains(impresora.getIdEquipo());
        assertThat(service.idPorCodigoOSerie("   ")).isEmpty();
    }

    @Test
    @DisplayName("Un equipo sin movimientos ni documentos debe dar listas vacías")
    void cuandoElEquipoEsNuevo_debeTenerHistorialYDocumentosVacios() {
        // WHEN + THEN
        assertThat(service.historial(impresora.getIdEquipo())).isEmpty();
        assertThat(service.documentos(impresora.getIdEquipo())).isEmpty();
        assertThat(service.asignacionAbierta(impresora.getIdEquipo())).isEmpty();
    }

    private TipoEquipo tipo(String nombre, String categoria) {
        TipoEquipo tipo = new TipoEquipo();
        tipo.setNombre(nombre);
        tipo.setCategoria(categoria);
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

    private EstadoEquipoEntidad estado(String codigo) {
        EstadoEquipoEntidad estado = new EstadoEquipoEntidad();
        estado.setCodigo(codigo);
        estado.setNombre(codigo);
        return em.persist(estado);
    }

    private Equipo equipo(int empresa, Modelo modelo, EstadoEquipoEntidad estado, String serie,
                          EmpresaCliente propietario) {
        Equipo equipo = new Equipo();
        equipo.setIdEmpresaSoporte(empresa);
        equipo.setModelo(modelo);
        equipo.setEstado(estado);
        equipo.setNumeroSerie(serie);
        equipo.setClientePropietario(propietario);
        equipo.setCodigoQr(UUID.randomUUID());
        equipo.setIdUsuarioRegistro(1);
        return em.persist(equipo);
    }

    private static String codigo(Equipo equipo) {
        return "EQ-%06d".formatted(equipo.getIdEquipo());
    }

    /** Lo que en PostgreSQL arma la vista v_inventario_equipos. */
    private void enVista(Equipo e, String tipo, String categoria, String marca, String modelo, String estado,
                         String propietario) {
        em.getEntityManager().createNativeQuery("""
                        INSERT INTO v_inventario_equipos (id_equipo, id_empresa_soporte, codigo_activo, codigo_qr,
                            numero_serie, tipo_equipo, categoria_equipo, marca, modelo, estado, cliente_propietario)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """)
                .setParameter(1, e.getIdEquipo())
                .setParameter(2, e.getIdEmpresaSoporte())
                .setParameter(3, codigo(e))
                .setParameter(4, e.getCodigoQr())
                .setParameter(5, e.getNumeroSerie())
                .setParameter(6, tipo)
                .setParameter(7, categoria)
                .setParameter(8, marca)
                .setParameter(9, modelo)
                .setParameter(10, estado)
                .setParameter(11, propietario)
                .executeUpdate();
    }
}
