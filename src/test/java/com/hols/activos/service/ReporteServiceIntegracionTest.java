package com.hols.activos.service;

import com.hols.activos.constant.FormatoReporte;
import com.hols.activos.model.EmpresaCliente;
import com.hols.activos.model.Equipo;
import com.hols.activos.model.EstadoEquipoEntidad;
import com.hols.activos.model.Marca;
import com.hols.activos.model.Modelo;
import com.hols.activos.model.TipoEquipo;
import com.hols.activos.model.dto.ReporteDTO.FiltroInventario;
import com.hols.activos.model.dto.ReporteDTO.Inventario;
import com.hols.activos.model.dto.ReporteDTO.InventarioFila;
import com.hols.activos.util.ExcelGenerator;
import com.hols.activos.util.ReportePdfGenerator;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * Prueba de integración del reporte de inventario: ReporteService + DAO + filtros
 * sobre H2, y los archivos reales que arman Apache POI (Excel) y OpenPDF.
 */
@DataJpaTest
@ActiveProfiles("test")
@Import({ReporteService.class, ExcelGenerator.class, ReportePdfGenerator.class})
class ReporteServiceIntegracionTest {

    private static final int EMPRESA = 1;
    private static final FiltroInventario SIN_FILTROS = new FiltroInventario(null, null, null, null, null, null);

    @Autowired
    private ReporteService service;

    @Autowired
    private TestEntityManager em;

    @MockitoBean
    private ContextoOperacion contexto;

    private TipoEquipo tipoImpresora;
    private EmpresaCliente yaku;

    @BeforeEach
    void setUp() {
        // GIVEN: una laptop asignada (octubre) y una impresora disponible (noviembre) en la empresa 1
        when(contexto.empresa()).thenReturn(EMPRESA);
        TipoEquipo laptop = tipo("Laptop", "COMPUTO");
        tipoImpresora = tipo("Impresora", "IMPRESION");
        Marca dell = marca("Dell");
        Marca hp = marca("HP");
        EstadoEquipoEntidad estado = new EstadoEquipoEntidad();
        estado.setCodigo("DISPONIBLE");
        estado.setNombre("Disponible");
        em.persist(estado);
        yaku = new EmpresaCliente();
        yaku.setIdEmpresaSoporte(EMPRESA);
        yaku.setRuc("20601234567");
        yaku.setRazonSocial("Yaku Travel S.A.C.");
        em.persist(yaku);

        Equipo laptopYaku = equipo(EMPRESA, modelo("Latitude 5440", dell, laptop), estado, "DL5440-0001", yaku);
        Equipo impresora = equipo(EMPRESA, modelo("LaserJet M404", hp, tipoImpresora), estado, "HP-M404-0002", null);
        Equipo ajeno = equipo(2, modelo("ProBook 450", hp, laptop), estado, "HP-450-0003", null);
        em.flush();
        registradoEl(laptopYaku, LocalDate.of(2026, 10, 10));
        registradoEl(impresora, LocalDate.of(2026, 11, 1));
        enVista(laptopYaku, "Laptop", "COMPUTO", "Dell", "Latitude 5440", "ASIGNADO", "Yaku Travel S.A.C.");
        enVista(impresora, "Impresora", "IMPRESION", "HP", "LaserJet M404", "DISPONIBLE", null);
        enVista(ajeno, "Laptop", "COMPUTO", "HP", "ProBook 450", "DISPONIBLE", null);
        em.clear();
    }

    @Test
    @DisplayName("El inventario debe traer solo la empresa propia, con totales por estado")
    void cuandoGeneraElInventarioSinFiltros_debeContarPorEstado() {
        // WHEN
        Inventario inventario = service.inventario(SIN_FILTROS);

        // THEN
        assertThat(inventario.total()).isEqualTo(2);
        assertThat(inventario.totalesPorEstado()).containsEntry("ASIGNADO", 1L).containsEntry("DISPONIBLE", 1L);
    }

    @Test
    @DisplayName("Debe filtrar por categoría y por estado sin importar espacios ni mayúsculas")
    void cuandoFiltraPorCategoriaYEstado_debeRetornarElQueCorresponde() {
        // WHEN
        Inventario computo = service.inventario(new FiltroInventario(null, null, " computo ", null, null, null));
        Inventario disponibles = service.inventario(new FiltroInventario(null, null, null, "disponible", null, null));

        // THEN
        assertThat(computo.datos()).extracting(InventarioFila::modelo).containsExactly("Latitude 5440");
        assertThat(disponibles.datos()).extracting(InventarioFila::modelo).containsExactly("LaserJet M404");
    }

    @Test
    @DisplayName("Debe filtrar por cliente propietario y por tipo de equipo")
    void cuandoFiltraPorClienteYTipo_debeRetornarUnEquipoCadaUno() {
        // WHEN
        Inventario deYaku = service.inventario(new FiltroInventario(yaku.getIdCliente(), null, null, null, null, null));
        Inventario impresoras = service.inventario(
                new FiltroInventario(null, tipoImpresora.getIdTipoEquipo(), null, null, null, null));

        // THEN
        assertThat(deYaku.datos()).extracting(InventarioFila::numeroSerie).containsExactly("DL5440-0001");
        assertThat(impresoras.datos()).extracting(InventarioFila::numeroSerie).containsExactly("HP-M404-0002");
    }

    @Test
    @DisplayName("Debe filtrar por la fecha en que se registró el equipo")
    void cuandoFiltraPorFechaDeRegistro_debeRespetarElRango() {
        // WHEN
        Inventario desdeNoviembre = service.inventario(
                new FiltroInventario(null, null, null, null, LocalDate.of(2026, 10, 25), null));
        Inventario hastaOctubre = service.inventario(
                new FiltroInventario(null, null, null, null, null, LocalDate.of(2026, 10, 15)));

        // THEN
        assertThat(desdeNoviembre.datos()).extracting(InventarioFila::modelo).containsExactly("LaserJet M404");
        assertThat(hastaOctubre.datos()).extracting(InventarioFila::modelo).containsExactly("Latitude 5440");
    }

    @Test
    @DisplayName("Exportar a Excel debe generar un .xlsx real con el título del reporte")
    void cuandoExportaAExcel_debeGenerarUnLibroConElTitulo() throws Exception {
        // WHEN
        byte[] xlsx = service.exportarInventario(SIN_FILTROS, FormatoReporte.XLSX);

        // THEN: Apache POI lo vuelve a abrir como lo haría Excel
        try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            assertThat(libro.getSheetAt(0).getRow(0).getCell(0).getStringCellValue())
                    .isEqualTo("Inventario general de equipos");
        }
    }

    @Test
    @DisplayName("Exportar a PDF debe generar un archivo PDF")
    void cuandoExportaAPdf_debeEmpezarConLaFirmaDePdf() {
        // WHEN
        byte[] pdf = service.exportarInventario(
                new FiltroInventario(yaku.getIdCliente(), null, "COMPUTO", "ASIGNADO", null, null), FormatoReporte.PDF);

        // THEN
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }

    @Test
    @DisplayName("JSON no es un formato de archivo: debe rechazarse")
    void cuandoPideExportarEnJson_debeLanzarExcepcion() {
        // WHEN + THEN
        assertThatThrownBy(() -> service.exportarInventario(SIN_FILTROS, FormatoReporte.JSON))
                .isInstanceOf(IllegalArgumentException.class);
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

    /** En PostgreSQL created_at lo pone la BD; en H2 se fija a mano. */
    private void registradoEl(Equipo equipo, LocalDate fecha) {
        em.getEntityManager().createNativeQuery("UPDATE equipos SET created_at = ? WHERE id_equipo = ?")
                .setParameter(1, fecha.atTime(10, 0).atOffset(ZoneOffset.ofHours(-5)))
                .setParameter(2, equipo.getIdEquipo())
                .executeUpdate();
    }

    private void enVista(Equipo e, String tipo, String categoria, String marca, String modelo, String estado,
                         String propietario) {
        em.getEntityManager().createNativeQuery("""
                        INSERT INTO v_inventario_equipos (id_equipo, id_empresa_soporte, codigo_activo, codigo_qr,
                            numero_serie, tipo_equipo, categoria_equipo, marca, modelo, estado, cliente_propietario,
                            fecha_asignacion, garantia_vigente)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """)
                .setParameter(1, e.getIdEquipo())
                .setParameter(2, e.getIdEmpresaSoporte())
                .setParameter(3, "EQ-%06d".formatted(e.getIdEquipo()))
                .setParameter(4, e.getCodigoQr())
                .setParameter(5, e.getNumeroSerie())
                .setParameter(6, tipo)
                .setParameter(7, categoria)
                .setParameter(8, marca)
                .setParameter(9, modelo)
                .setParameter(10, estado)
                .setParameter(11, propietario)
                .setParameter(12, OffsetDateTime.of(2026, 10, 12, 9, 0, 0, 0, ZoneOffset.ofHours(-5)))
                .setParameter(13, true)
                .executeUpdate();
    }
}
