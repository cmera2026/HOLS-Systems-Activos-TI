package com.hols.activos.dao;

import com.hols.activos.model.Auditoria;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AuditoriaDAO extends JpaRepository<Auditoria, Long>, JpaSpecificationExecutor<Auditoria> {

    @Override
    @EntityGraph(attributePaths = "usuario")
    Page<Auditoria> findAll(Specification<Auditoria> filtro, Pageable pagina);

    @EntityGraph(attributePaths = "usuario")
    Optional<Auditoria> findByIdAuditoriaAndIdEmpresaSoporte(Long idAuditoria, Integer idEmpresaSoporte);

    /**
     * LOGIN y LOGOUT no pasan por ningún trigger, así que se insertan a mano.
     * ip_origen es INET: se castea en SQL y se manda NULL si la IP no es válida.
     */
    @Modifying
    @Query(value = """
            INSERT INTO auditoria (id_empresa_soporte, id_usuario, accion, ip_origen)
            VALUES (:idEmpresa, :idUsuario, :accion, CAST(:ip AS INET))
            """, nativeQuery = true)
    void registrarAcceso(@Param("idEmpresa") Integer idEmpresaSoporte,
                         @Param("idUsuario") Integer idUsuario,
                         @Param("accion") String accion,
                         @Param("ip") String ip);
}
