package com.hols.activos.dao;

import com.hols.activos.model.TipoDocumento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TipoDocumentoDAO extends JpaRepository<TipoDocumento, Short> {

    List<TipoDocumento> findAllByOrderByNombre();

    Optional<TipoDocumento> findByCodigo(String codigo);
}
