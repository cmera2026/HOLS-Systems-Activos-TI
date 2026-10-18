package com.hols.activos.dao;

import com.hols.activos.model.Colaborador;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ColaboradorDAO extends JpaRepository<Colaborador, Integer> {

    List<Colaborador> findByClienteIdClienteOrderByApellidosAscNombresAsc(Integer idCliente);

    Optional<Colaborador> findByIdColaboradorAndClienteIdCliente(Integer idColaborador, Integer idCliente);

    boolean existsByClienteIdClienteAndNumeroDocumento(Integer idCliente, String numeroDocumento);

    /** Colaboradores activos de todos los clientes de la empresa (formulario de asignación). */
    @EntityGraph(attributePaths = "cliente")
    List<Colaborador> findByClienteIdEmpresaSoporteAndActivoTrueOrderByApellidosAscNombresAsc(Integer idEmpresaSoporte);
}
