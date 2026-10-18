package com.hols.activos.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.time.OffsetDateTime;

/**
 * Log de operaciones (solo lectura). Las filas de INSERT/UPDATE/DELETE las pone
 * fn_auditar; LOGIN y LOGOUT se insertan con AuditoriaDAO.registrarAcceso.
 * datos_anteriores/datos_nuevos (JSONB) e ip_origen (INET) se leen como texto.
 */
@Entity
@Immutable
@Table(name = "auditoria")
@Getter
@NoArgsConstructor
public class Auditoria {

    @Id
    @Column(name = "id_auditoria")
    private Long idAuditoria;

    @Column(name = "id_empresa_soporte")
    private Integer idEmpresaSoporte;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario")
    private Usuario usuario;

    @Column
    private String accion;

    @Column(name = "tabla_afectada")
    private String tablaAfectada;

    @Column(name = "id_registro")
    private Long idRegistro;

    @Column(name = "datos_anteriores")
    private String datosAnteriores;

    @Column(name = "datos_nuevos")
    private String datosNuevos;

    @Column(name = "ip_origen")
    private String ipOrigen;

    @Column
    private OffsetDateTime fecha;
}
