package com.hols.activos.dao;

import com.hols.activos.model.Usuario;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioDAO extends JpaRepository<Usuario, Integer> {

    /** Login: el correo no distingue mayúsculas (índice único sobre lower(email)). */
    @Query("""
            select u from Usuario u
            join fetch u.rol r
            left join fetch r.permisos
            where lower(u.email) = lower(:email)
            """)
    Optional<Usuario> buscarParaLogin(@Param("email") String email);

    @Query("""
            select u from Usuario u
            join fetch u.rol r
            left join fetch r.permisos
            where u.idUsuario = :idUsuario
            """)
    Optional<Usuario> buscarConPermisos(@Param("idUsuario") Integer idUsuario);

    @EntityGraph(attributePaths = "rol")
    List<Usuario> findByIdEmpresaSoporteOrderByApellidosAscNombresAsc(Integer idEmpresaSoporte);

    @EntityGraph(attributePaths = "rol")
    Optional<Usuario> findByIdUsuarioAndIdEmpresaSoporte(Integer idUsuario, Integer idEmpresaSoporte);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdUsuarioNot(String email, Integer idUsuario);
}
