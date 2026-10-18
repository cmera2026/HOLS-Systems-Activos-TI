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
 * Historial del equipo. Lo escriben los triggers; desde Java solo se lee
 * (la BD bloquea UPDATE y DELETE en esta tabla).
 */
@Entity
@Immutable
@Table(name = "movimientos")
@Getter
@NoArgsConstructor
public class Movimiento {

    @Id
    @Column(name = "id_movimiento")
    private Long idMovimiento;

    @Column(name = "id_equipo")
    private Integer idEquipo;

    /** REGISTRO, ASIGNACION, DEVOLUCION, CAMBIO_ESTADO o MANTENIMIENTO. */
    @Column(name = "tipo_movimiento")
    private String tipoMovimiento;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_estado_anterior")
    private EstadoEquipoEntidad estadoAnterior;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_estado_nuevo")
    private EstadoEquipoEntidad estadoNuevo;

    @Column(name = "id_asignacion")
    private Integer idAsignacion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario")
    private Usuario usuario;

    @Column(columnDefinition = "text")
    private String observacion;

    @Column
    private OffsetDateTime fecha;
}
