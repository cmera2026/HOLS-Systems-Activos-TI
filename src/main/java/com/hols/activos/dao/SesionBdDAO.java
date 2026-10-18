package com.hols.activos.dao;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Le dice a PostgreSQL quién está operando. fn_auditar lee estas variables
 * para llenar id_usuario e ip_origen en la auditoría.
 * <p>
 * set_config(..., true) dura solo hasta el fin de la transacción, por eso
 * este método exige una transacción abierta: fuera de ella no serviría de nada.
 */
@Repository
public class SesionBdDAO {

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional(propagation = Propagation.MANDATORY)
    public void identificar(Integer idUsuario, Integer idEmpresaSoporte, String ip) {
        entityManager.createNativeQuery("""
                        SELECT set_config('app.id_usuario', ?1, true),
                               set_config('app.id_empresa_soporte', ?2, true),
                               set_config('app.ip', ?3, true)
                        """)
                .setParameter(1, texto(idUsuario))
                .setParameter(2, texto(idEmpresaSoporte))
                .setParameter(3, ip == null ? "" : ip)
                .getSingleResult();
    }

    private static String texto(Integer valor) {
        return valor == null ? "" : valor.toString();
    }
}
