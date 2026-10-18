package com.hols.activos.dao;

import com.hols.activos.model.Documento;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DocumentoDAO extends JpaRepository<Documento, Integer> {

    @EntityGraph(attributePaths = "tipoDocumento")
    List<Documento> findByEquipoIdEquipoOrderByCreatedAtDesc(Integer idEquipo);

    /** El documento solo se entrega si su equipo es de la empresa del usuario. */
    @EntityGraph(attributePaths = {"tipoDocumento", "equipo"})
    Optional<Documento> findByIdDocumentoAndEquipoIdEmpresaSoporte(Integer idDocumento, Integer idEmpresaSoporte);
}
