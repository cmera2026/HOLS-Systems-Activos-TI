package com.hols.activos.dao;

import com.hols.activos.model.Rol;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RolDAO extends JpaRepository<Rol, Short> {

    List<Rol> findAllByOrderByIdRol();

    Optional<Rol> findByCodigo(String codigo);

    @EntityGraph(attributePaths = "permisos")
    Optional<Rol> findConPermisosByIdRol(Short idRol);

    @EntityGraph(attributePaths = "permisos")
    List<Rol> findConPermisosByOrderByIdRol();
}
