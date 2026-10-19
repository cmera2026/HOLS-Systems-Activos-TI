package com.hols.activos.dao;

import com.hols.activos.model.InventarioEquipo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Consultas sobre las vistas de la BD. Los reportes salen de aquí y no se
 * guardan en tablas, así siempre están al día (OBN-05).
 */
public interface InventarioEquipoDAO extends JpaRepository<InventarioEquipo, Integer>,
        JpaSpecificationExecutor<InventarioEquipo> {

    Optional<InventarioEquipo> findByIdEquipoAndIdEmpresaSoporte(Integer idEquipo, Integer idEmpresaSoporte);

    Optional<InventarioEquipo> findByCodigoQrAndIdEmpresaSoporte(UUID codigoQr, Integer idEmpresaSoporte);

    Optional<InventarioEquipo> findFirstByIdEmpresaSoporteAndCodigoActivoIgnoreCase(Integer idEmpresaSoporte,
                                                                                    String codigoActivo);

    Optional<InventarioEquipo> findFirstByIdEmpresaSoporteAndNumeroSerieIgnoreCase(Integer idEmpresaSoporte,
                                                                                   String numeroSerie);

    /** Garantías vencidas de equipos que siguen en uso (los descartados ya no importan). */
    List<InventarioEquipo> findTop5ByIdEmpresaSoporteAndGarantiaVigenteFalseAndEstadoNotOrderByFechaFinGarantiaDesc(
            Integer idEmpresaSoporte, String estadoExcluido);

    @Query(value = """
            SELECT estado, cantidad
            FROM v_disponibilidad
            WHERE id_empresa_soporte = :idEmpresa
            ORDER BY estado
            """, nativeQuery = true)
    List<DisponibilidadFila> disponibilidad(@Param("idEmpresa") Integer idEmpresaSoporte);

    @Query(value = """
            SELECT COALESCE(cliente_propietario, 'Stock propio')        AS "cliente",
                   COUNT(*)                                             AS "total",
                   COUNT(*) FILTER (WHERE estado = 'ASIGNADO')          AS "asignados",
                   COUNT(*) FILTER (WHERE estado = 'DISPONIBLE')        AS "disponibles",
                   COUNT(*) FILTER (WHERE estado = 'EN_REPARACION')     AS "enReparacion",
                   COUNT(*) FILTER (WHERE estado = 'DESCARTADO')        AS "descartados"
            FROM v_inventario_equipos
            WHERE id_empresa_soporte = :idEmpresa
            GROUP BY 1
            ORDER BY 1
            """, nativeQuery = true)
    List<ResumenClienteFila> resumenPorCliente(@Param("idEmpresa") Integer idEmpresaSoporte);

    @Query(value = """
            SELECT u.nombres || ' ' || u.apellidos AS "tecnico",
                   e.codigo_activo                 AS "codigoActivo",
                   mo.nombre                       AS "modelo",
                   c.razon_social                  AS "cliente",
                   a.fecha_asignacion              AS "fechaAsignacion",
                   a.fecha_devolucion              AS "fechaDevolucion",
                   ed.codigo                       AS "condicionDevolucion"
            FROM asignaciones a
            JOIN usuarios u          ON u.id_usuario = a.id_tecnico
            JOIN equipos e           ON e.id_equipo = a.id_equipo
            JOIN modelos mo          ON mo.id_modelo = e.id_modelo
            JOIN empresas_cliente c  ON c.id_cliente = a.id_cliente
            LEFT JOIN estados_equipo ed ON ed.id_estado = a.id_estado_devolucion
            WHERE e.id_empresa_soporte = :idEmpresa
              AND a.fecha_asignacion BETWEEN :desde AND :hasta
            ORDER BY 1, a.fecha_asignacion
            """, nativeQuery = true)
    List<EntregaTecnicoFila> entregasPorTecnico(@Param("idEmpresa") Integer idEmpresaSoporte,
                                                @Param("desde") OffsetDateTime desde,
                                                @Param("hasta") OffsetDateTime hasta);

    @Query(value = """
            SELECT plan                AS "plan",
                   precio_por_equipo   AS "precioPorEquipo",
                   equipos_facturables AS "equiposFacturables",
                   monto_mensual_soles AS "montoMensual"
            FROM v_facturacion_estimada
            WHERE id_empresa_soporte = :idEmpresa
            """, nativeQuery = true)
    Optional<FacturacionFila> facturacion(@Param("idEmpresa") Integer idEmpresaSoporte);

    interface FacturacionFila {
        String getPlan();

        BigDecimal getPrecioPorEquipo();

        Long getEquiposFacturables();

        BigDecimal getMontoMensual();
    }

    interface DisponibilidadFila {
        String getEstado();

        Long getCantidad();
    }

    interface ResumenClienteFila {
        String getCliente();

        Long getTotal();

        Long getAsignados();

        Long getDisponibles();

        Long getEnReparacion();

        Long getDescartados();
    }

    interface EntregaTecnicoFila {
        String getTecnico();

        String getCodigoActivo();

        String getModelo();

        String getCliente();

        // En consultas nativas PostgreSQL entrega timestamptz como Instant
        Instant getFechaAsignacion();

        Instant getFechaDevolucion();

        String getCondicionDevolucion();
    }
}
