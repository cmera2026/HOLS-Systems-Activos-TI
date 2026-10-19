package com.hols.activos.service;

import com.google.common.collect.ImmutableMap;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.constant.EstadoEquipo;
import com.hols.activos.constant.FormatoReporte;
import com.hols.activos.dao.InventarioEquipoDAO;
import com.hols.activos.exception.ReglaNegocioException;
import com.hols.activos.model.InventarioEquipo;
import com.hols.activos.model.dto.ReporteDTO.Disponibilidad;
import com.hols.activos.model.dto.ReporteDTO.DisponibilidadItem;
import com.hols.activos.model.dto.ReporteDTO.Facturacion;
import com.hols.activos.model.dto.ReporteDTO.FiltroInventario;
import com.hols.activos.model.dto.ReporteDTO.Inventario;
import com.hols.activos.model.dto.ReporteDTO.InventarioFila;
import com.hols.activos.model.dto.ReporteDTO.PorCliente;
import com.hols.activos.model.dto.ReporteDTO.PorTecnico;
import com.hols.activos.util.ExcelGenerator;
import com.hols.activos.util.ReportePdfGenerator;
import com.hols.activos.util.TablaReporte;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.hols.activos.dao.Especificaciones.todos;
import static com.hols.activos.dao.InventarioEquipoFiltros.conEstado;
import static com.hols.activos.dao.InventarioEquipoFiltros.deCategoria;
import static com.hols.activos.dao.InventarioEquipoFiltros.deEmpresa;
import static com.hols.activos.dao.InventarioEquipoFiltros.dePropietario;
import static com.hols.activos.dao.InventarioEquipoFiltros.deTipo;
import static com.hols.activos.dao.InventarioEquipoFiltros.registradoEntre;

/**
 * Reportes SS-03 (CU-12, CU-13, CU-14). Salen de las vistas de la BD y se
 * entregan en JSON para la pantalla o en Excel para descargar.
 */
@Service
@Transactional(readOnly = true)
public class ReporteService {

    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");
    private static final int MAX_DIAS_POR_TECNICO = 366;

    private final InventarioEquipoDAO inventarioDAO;
    private final ExcelGenerator excel;
    private final ReportePdfGenerator pdf;
    private final ContextoOperacion contexto;

    public ReporteService(InventarioEquipoDAO inventarioDAO, ExcelGenerator excel, ReportePdfGenerator pdf,
                          ContextoOperacion contexto) {
        this.inventarioDAO = inventarioDAO;
        this.excel = excel;
        this.pdf = pdf;
        this.contexto = contexto;
    }

    /** El mismo contenido sale en Excel o en PDF. */
    private byte[] exportar(TablaReporte tabla, FormatoReporte formato) {
        return switch (formato) {
            case PDF -> pdf.generar(tabla);
            case XLSX -> excel.generar(tabla);
            case JSON -> throw new IllegalArgumentException("JSON no es un formato de archivo");
        };
    }

    // ---------------------------------------------------------------- CU-13

    /** Siempre devuelve los cuatro estados, aunque alguno tenga 0 (tarjetas del panel). */
    public Disponibilidad disponibilidad() {
        Map<String, Long> porEstado = inventarioDAO.disponibilidad(contexto.empresa()).stream()
                .collect(Collectors.toMap(InventarioEquipoDAO.DisponibilidadFila::getEstado,
                        InventarioEquipoDAO.DisponibilidadFila::getCantidad));
        List<DisponibilidadItem> estados = Arrays.stream(EstadoEquipo.values())
                .map(e -> new DisponibilidadItem(e.name(), porEstado.getOrDefault(e.name(), 0L)))
                .toList();
        long total = estados.stream().mapToLong(DisponibilidadItem::cantidad).sum();
        return new Disponibilidad(total, estados);
    }

    // ---------------------------------------------------------------- CU-12

    public Inventario inventario(FiltroInventario filtro) {
        validarRango(filtro.desde(), filtro.hasta());
        String estado = estadoValido(filtro.estado());
        Specification<InventarioEquipo> spec = todos(
                deEmpresa(contexto.empresa()),
                dePropietario(filtro.idCliente()),
                deTipo(filtro.idTipo()),
                deCategoria(filtro.categoria() == null ? null : filtro.categoria().trim().toUpperCase()),
                conEstado(estado),
                registradoEntre(filtro.desde(), filtro.hasta()));

        List<InventarioFila> filas = inventarioDAO.findAll(spec, Sort.by("codigoActivo")).stream()
                .map(InventarioFila::desde)
                .toList();
        Map<String, Long> totales = filas.stream()
                .collect(Collectors.groupingBy(InventarioFila::estado, LinkedHashMap::new, Collectors.counting()));
        return new Inventario(filas.size(), totales, filas);
    }

    public byte[] exportarInventario(FiltroInventario filtro, FormatoReporte formato) {
        Inventario reporte = inventario(filtro);
        List<List<Object>> filas = reporte.datos().stream()
                .map(f -> List.<Object>of(texto(f.codigoActivo()), texto(f.numeroSerie()), f.tipoEquipo(),
                        f.categoriaEquipo(), f.marca(), f.modelo(), f.estado(), texto(f.clientePropietario()),
                        texto(f.clienteAsignado()), texto(f.colaboradorAsignado()), texto(f.tecnicoResponsable()),
                        texto(f.ubicacion()), texto(f.fechaAsignacion()), texto(f.garantiaVigente())))
                .toList();
        String resumen = reporte.totalesPorEstado().entrySet().stream()
                .map(e -> e.getKey() + ": " + e.getValue())
                .collect(Collectors.joining(" · "));

        return exportar(new TablaReporte("Inventario general de equipos", filtrosUsados(filtro),
                List.of("Código", "Serie", "Tipo", "Categoría", "Marca", "Modelo", "Estado", "Cliente propietario",
                        "Cliente asignado", "Colaborador", "Técnico", "Ubicación", "Fecha asignación",
                        "Garantía vigente"),
                filas,
                totalesEnPrimeraColumna("Total: " + reporte.total(), resumen)), formato);
    }

    // ---------------------------------------------------------------- CU-14

    public List<PorCliente> porCliente() {
        return inventarioDAO.resumenPorCliente(contexto.empresa()).stream().map(PorCliente::desde).toList();
    }

    public byte[] exportarPorCliente(FormatoReporte formato) {
        List<PorCliente> datos = porCliente();
        List<List<Object>> filas = datos.stream()
                .map(c -> List.<Object>of(c.cliente(), c.total(), c.asignados(), c.disponibles(),
                        c.enReparacion(), c.descartados()))
                .toList();
        List<Object> totales = List.of("TOTAL",
                suma(datos, PorCliente::total), suma(datos, PorCliente::asignados), suma(datos, PorCliente::disponibles),
                suma(datos, PorCliente::enReparacion), suma(datos, PorCliente::descartados));

        return exportar(new TablaReporte("Equipos por cliente", Map.of(),
                List.of("Cliente", "Total", "Asignados", "Disponibles", "En reparación", "Descartados"),
                filas, totales), formato);
    }

    public List<PorTecnico> porTecnico(LocalDate desde, LocalDate hasta) {
        LocalDate fin = hasta == null ? LocalDate.now(ZONA_LIMA) : hasta;
        LocalDate inicio = desde == null ? fin.minusDays(30) : desde;
        validarRango(inicio, fin);
        if (inicio.plusDays(MAX_DIAS_POR_TECNICO).isBefore(fin)) {
            throw new ReglaNegocioException(CodigoError.DATOS_INVALIDOS, "El rango no puede pasar de un año.");
        }
        return inventarioDAO.entregasPorTecnico(contexto.empresa(),
                        inicio.atStartOfDay(ZONA_LIMA).toOffsetDateTime(),
                        fin.plusDays(1).atStartOfDay(ZONA_LIMA).toOffsetDateTime().minusNanos(1000))
                .stream()
                .map(PorTecnico::desde)
                .toList();
    }

    public byte[] exportarPorTecnico(LocalDate desde, LocalDate hasta, FormatoReporte formato) {
        List<PorTecnico> datos = porTecnico(desde, hasta);
        List<List<Object>> filas = datos.stream()
                .map(t -> List.<Object>of(t.tecnico(), t.codigoActivo(), t.modelo(), t.cliente(),
                        t.fechaAsignacion(), texto(t.fechaDevolucion()), texto(t.condicionDevolucion())))
                .toList();
        Map<String, String> filtros = new LinkedHashMap<>();
        filtros.put("Desde", String.valueOf(desde == null ? "últimos 30 días" : desde));
        filtros.put("Hasta", String.valueOf(hasta == null ? "hoy" : hasta));

        return exportar(new TablaReporte("Entregas y devoluciones por técnico", filtros,
                List.of("Técnico", "Código", "Modelo", "Cliente", "Fecha asignación", "Fecha devolución", "Condición"),
                filas, totalesEnPrimeraColumna("Total: " + datos.size())), formato);
    }

    // ------------------------------------------------------ Lean Canvas

    /**
     * Cobro mensual estimado según el plan contratado (vista v_facturacion_estimada).
     * No cuenta equipos descartados. Solo lo ve el Administrador.
     */
    public Facturacion facturacion() {
        return inventarioDAO.facturacion(contexto.empresa())
                .map(Facturacion::desde)
                .orElseThrow(() -> new IllegalStateException("La empresa no tiene plan asignado"));
    }

    // -------------------------------------------------------------- helpers

    private static String estadoValido(String estado) {
        if (estado == null || estado.isBlank()) {
            return null;
        }
        return EstadoEquipo.desde(estado).map(Enum::name)
                .orElseThrow(() -> new ReglaNegocioException(CodigoError.DATOS_INVALIDOS,
                        "Estado '" + estado + "' no existe."));
    }

    private static void validarRango(LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null && hasta.isBefore(desde)) {
            throw new ReglaNegocioException(CodigoError.DATOS_INVALIDOS, "La fecha 'hasta' es anterior a 'desde'.");
        }
    }

    private static Map<String, String> filtrosUsados(FiltroInventario f) {
        ImmutableMap.Builder<String, String> filtros = ImmutableMap.builder();
        if (f.idCliente() != null) filtros.put("Cliente (id)", f.idCliente().toString());
        if (f.idTipo() != null) filtros.put("Tipo (id)", f.idTipo().toString());
        if (f.categoria() != null) filtros.put("Categoría", f.categoria());
        if (f.estado() != null) filtros.put("Estado", f.estado());
        if (f.desde() != null) filtros.put("Registrado desde", f.desde().toString());
        if (f.hasta() != null) filtros.put("Registrado hasta", f.hasta().toString());
        return filtros.build();
    }

    private static List<Object> totalesEnPrimeraColumna(String... textos) {
        return Arrays.<Object>asList(textos);
    }

    private static <T> long suma(List<T> datos, Function<T, Long> campo) {
        return datos.stream().mapToLong(campo::apply).sum();
    }

    /** List.of no acepta null; en Excel un vacío se ve igual. */
    private static Object texto(Object valor) {
        return valor == null ? "" : valor;
    }
}
