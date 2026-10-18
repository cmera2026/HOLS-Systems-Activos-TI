package com.hols.activos.dao;

import com.hols.activos.model.EmpresaCliente;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EmpresaClienteDAO extends JpaRepository<EmpresaCliente, Integer> {

    List<EmpresaCliente> findByIdEmpresaSoporteOrderByRazonSocial(Integer idEmpresaSoporte);

    Optional<EmpresaCliente> findByIdClienteAndIdEmpresaSoporte(Integer idCliente, Integer idEmpresaSoporte);

    boolean existsByIdEmpresaSoporteAndRuc(Integer idEmpresaSoporte, String ruc);

    boolean existsByIdEmpresaSoporteAndRucAndIdClienteNot(Integer idEmpresaSoporte, String ruc, Integer idCliente);
}
