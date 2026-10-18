package com.hols.activos.dao;

import com.hols.activos.model.Equipo;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EquipoDAO extends JpaRepository<Equipo, Integer> {

    @EntityGraph(attributePaths = {"modelo", "modelo.marca", "modelo.tipoEquipo", "estado", "clientePropietario"})
    Optional<Equipo> findByIdEquipoAndIdEmpresaSoporte(Integer idEquipo, Integer idEmpresaSoporte);

    Optional<Equipo> findFirstByIdEmpresaSoporteAndNumeroSerie(Integer idEmpresaSoporte, String numeroSerie);

    @Query("select e.estado.codigo from Equipo e where e.idEquipo = :id")
    Optional<String> buscarCodigoEstado(@Param("id") Integer idEquipo);

    /**
     * CU-10. Se usa la función de la BD para que el cambio quede en movimientos.
     * Como devuelve VOID se llama desde el FROM y se selecciona una constante.
     */
    @Query(value = """
            SELECT 1 FROM fn_cambiar_estado_equipo(
                :idEquipo, CAST(:codigo AS VARCHAR), :idUsuario, CAST(:observacion AS TEXT))
            """, nativeQuery = true)
    Integer cambiarEstado(@Param("idEquipo") Integer idEquipo,
                          @Param("codigo") String codigoEstado,
                          @Param("idUsuario") Integer idUsuario,
                          @Param("observacion") String observacion);
}
