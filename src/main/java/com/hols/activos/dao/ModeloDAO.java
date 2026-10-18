package com.hols.activos.dao;

import com.hols.activos.model.Modelo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ModeloDAO extends JpaRepository<Modelo, Integer> {

    /** En "Registrar equipo" primero se elige el tipo y luego el modelo filtrado. */
    @Query("""
            select m from Modelo m
            join fetch m.marca ma
            join fetch m.tipoEquipo t
            where (:idMarca is null or ma.idMarca = :idMarca)
              and (:idTipo is null or t.idTipoEquipo = :idTipo)
            order by ma.nombre, m.nombre
            """)
    List<Modelo> buscar(@Param("idMarca") Short idMarca, @Param("idTipo") Short idTipo);

    @Query("select m from Modelo m join fetch m.marca join fetch m.tipoEquipo where m.idModelo = :id")
    Optional<Modelo> buscarConDetalle(@Param("id") Integer idModelo);
}
