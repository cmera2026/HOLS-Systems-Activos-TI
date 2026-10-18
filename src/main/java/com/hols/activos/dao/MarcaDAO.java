package com.hols.activos.dao;

import com.hols.activos.model.Marca;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MarcaDAO extends JpaRepository<Marca, Short> {

    List<Marca> findAllByOrderByNombre();
}
