package com.hols.activos.dao;

import com.hols.activos.model.EstadoEquipoEntidad;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EstadoEquipoDAO extends JpaRepository<EstadoEquipoEntidad, Short> {

    Optional<EstadoEquipoEntidad> findByCodigo(String codigo);

    List<EstadoEquipoEntidad> findAllByOrderByIdEstado();
}
