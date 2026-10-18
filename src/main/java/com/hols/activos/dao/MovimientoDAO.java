package com.hols.activos.dao;

import com.hols.activos.model.Movimiento;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;

public interface MovimientoDAO extends JpaRepository<Movimiento, Long> {

    @EntityGraph(attributePaths = {"estadoAnterior", "estadoNuevo", "usuario"})
    List<Movimiento> findByIdEquipoOrderByFechaDescIdMovimientoDesc(Integer idEquipo);

    /** "Últimos movimientos" del panel, solo de equipos de la empresa. */
    @Query("""
            select e.idEquipo as idEquipo, e.codigoActivo as codigoActivo, mo.nombre as modelo,
                   m.tipoMovimiento as tipo, en.codigo as estadoNuevo, m.observacion as observacion,
                   m.fecha as fecha
            from Movimiento m
            join m.estadoNuevo en, Equipo e
            join e.modelo mo
            where e.idEquipo = m.idEquipo and e.idEmpresaSoporte = :idEmpresa
            order by m.fecha desc, m.idMovimiento desc
            """)
    List<MovimientoReciente> recientes(@Param("idEmpresa") Integer idEmpresaSoporte, Limit limite);

    interface MovimientoReciente {
        Integer getIdEquipo();

        String getCodigoActivo();

        String getModelo();

        String getTipo();

        String getEstadoNuevo();

        String getObservacion();

        OffsetDateTime getFecha();
    }
}
