package com.hols.activos.dao;

import com.hols.activos.model.Equipo;
import com.hols.activos.model.InventarioEquipo;
import com.hols.activos.util.Textos;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * Filtros opcionales del buscador y del reporte de inventario. Cada uno es
 * una Specification que se combina con and(); si el valor es nulo no filtra.
 * Todo va parametrizado: el texto del usuario nunca se pega al SQL.
 */
public final class InventarioEquipoFiltros {

    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");

    private InventarioEquipoFiltros() {
    }

    public static Specification<InventarioEquipo> deEmpresa(Integer idEmpresaSoporte) {
        return (root, query, cb) -> cb.equal(root.get("idEmpresaSoporte"), idEmpresaSoporte);
    }

    /** Busca en código de activo, serie y modelo (CU-02). */
    public static Specification<InventarioEquipo> contiene(String texto) {
        String limpio = Textos.limpio(texto);
        if (limpio == null) {
            return null;
        }
        String patron = Textos.patronContiene(limpio);
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("codigoActivo")), patron, '\\'),
                cb.like(cb.lower(root.get("numeroSerie")), patron, '\\'),
                cb.like(cb.lower(root.get("modelo")), patron, '\\'));
    }

    public static Specification<InventarioEquipo> conEstado(String estado) {
        return estado == null ? null : (root, query, cb) -> cb.equal(root.get("estado"), estado);
    }

    public static Specification<InventarioEquipo> deCategoria(String categoria) {
        return categoria == null ? null : (root, query, cb) -> cb.equal(root.get("categoriaEquipo"), categoria);
    }

    // La vista no expone ids de tipo ni de cliente: se resuelven con una subconsulta a equipos

    public static Specification<InventarioEquipo> deTipo(Short idTipoEquipo) {
        if (idTipoEquipo == null) {
            return null;
        }
        return (root, query, cb) -> {
            Subquery<Integer> ids = query.subquery(Integer.class);
            var equipo = ids.from(Equipo.class);
            ids.select(equipo.get("idEquipo"))
                    .where(cb.equal(equipo.get("modelo").get("tipoEquipo").get("idTipoEquipo"), idTipoEquipo));
            return root.get("idEquipo").in(ids);
        };
    }

    public static Specification<InventarioEquipo> dePropietario(Integer idCliente) {
        if (idCliente == null) {
            return null;
        }
        return (root, query, cb) -> {
            Subquery<Integer> ids = query.subquery(Integer.class);
            var equipo = ids.from(Equipo.class);
            ids.select(equipo.get("idEquipo"))
                    .where(cb.equal(equipo.get("clientePropietario").get("idCliente"), idCliente));
            return root.get("idEquipo").in(ids);
        };
    }

    /** Rango por fecha de registro del equipo (reporte de inventario). */
    public static Specification<InventarioEquipo> registradoEntre(LocalDate desde, LocalDate hasta) {
        if (desde == null && hasta == null) {
            return null;
        }
        return (root, query, cb) -> {
            Subquery<Integer> ids = query.subquery(Integer.class);
            var equipo = ids.from(Equipo.class);
            var creado = equipo.<OffsetDateTime>get("createdAt");
            var condiciones = cb.conjunction();
            if (desde != null) {
                condiciones = cb.and(condiciones,
                        cb.greaterThanOrEqualTo(creado, desde.atStartOfDay(ZONA_LIMA).toOffsetDateTime()));
            }
            if (hasta != null) {
                condiciones = cb.and(condiciones,
                        cb.lessThan(creado, hasta.plusDays(1).atStartOfDay(ZONA_LIMA).toOffsetDateTime()));
            }
            ids.select(equipo.get("idEquipo")).where(condiciones);
            return root.get("idEquipo").in(ids);
        };
    }
}
