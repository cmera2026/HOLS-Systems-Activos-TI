package com.hols.activos.dao;

import com.hols.activos.model.Asignacion;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface AsignacionDAO extends JpaRepository<Asignacion, Integer>, JpaSpecificationExecutor<Asignacion> {

    @EntityGraph(attributePaths = {"equipo", "equipo.modelo", "cliente", "colaborador", "tecnico", "estadoDevolucion"})
    Optional<Asignacion> findConDetalleByIdAsignacionAndEquipoIdEmpresaSoporte(Integer idAsignacion,
                                                                               Integer idEmpresaSoporte);

    /** Todo lo que necesita el acta de entrega en una sola consulta. */
    @EntityGraph(attributePaths = {"equipo", "equipo.modelo", "equipo.modelo.marca", "equipo.modelo.tipoEquipo",
            "cliente", "colaborador", "tecnico", "estadoDevolucion"})
    Optional<Asignacion> findParaActaByIdAsignacionAndEquipoIdEmpresaSoporte(Integer idAsignacion,
                                                                             Integer idEmpresaSoporte);

    @Override
    @EntityGraph(attributePaths = {"equipo", "equipo.modelo", "cliente", "colaborador", "tecnico", "estadoDevolucion"})
    List<Asignacion> findAll(Specification<Asignacion> filtro, Sort orden);

    boolean existsByEquipoIdEquipoAndFechaDevolucionIsNull(Integer idEquipo);

    /** La asignación abierta del equipo (a lo sumo una, por el índice uq_asignacion_activa). */
    Optional<Asignacion> findFirstByEquipoIdEquipoAndFechaDevolucionIsNull(Integer idEquipo);
}
