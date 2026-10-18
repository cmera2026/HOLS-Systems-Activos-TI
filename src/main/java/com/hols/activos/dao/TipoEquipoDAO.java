package com.hols.activos.dao;

import com.hols.activos.model.TipoEquipo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TipoEquipoDAO extends JpaRepository<TipoEquipo, Short> {

    List<TipoEquipo> findAllByOrderByNombre();
}
