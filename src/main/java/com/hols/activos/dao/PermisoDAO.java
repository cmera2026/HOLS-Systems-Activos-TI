package com.hols.activos.dao;

import com.hols.activos.model.Permiso;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface PermisoDAO extends JpaRepository<Permiso, Short> {

    List<Permiso> findByCodigoIn(Collection<String> codigos);
}
