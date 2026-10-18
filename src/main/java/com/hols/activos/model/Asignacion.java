package com.hols.activos.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;

import java.time.OffsetDateTime;

/**
 * Entrega de un equipo a un cliente/colaborador. La devolución cierra la misma
 * fila; mientras fecha_devolucion sea NULL la asignación está abierta.
 * Los triggers de la BD cambian el estado del equipo y escriben el historial.
 */
@Entity
@Table(name = "asignaciones")
@DynamicUpdate
@Getter
@Setter
@NoArgsConstructor
public class Asignacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_asignacion")
    private Integer idAsignacion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_equipo", updatable = false)
    private Equipo equipo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_cliente", updatable = false)
    private EmpresaCliente cliente;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_colaborador")
    private Colaborador colaborador;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_tecnico")
    private Usuario tecnico;

    @Column(name = "id_usuario_registro", nullable = false, updatable = false)
    private Integer idUsuarioRegistro;

    @Column(name = "fecha_asignacion", nullable = false, updatable = false)
    private OffsetDateTime fechaAsignacion;

    @Column(length = 150)
    private String ubicacion;

    @Column(columnDefinition = "text")
    private String observaciones;

    @Column(name = "fecha_devolucion")
    private OffsetDateTime fechaDevolucion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_estado_devolucion")
    private EstadoEquipoEntidad estadoDevolucion;

    @Column(name = "id_usuario_devolucion")
    private Integer idUsuarioDevolucion;

    @Column(name = "observaciones_devolucion", columnDefinition = "text")
    private String observacionesDevolucion;

    public boolean estaAbierta() {
        return fechaDevolucion == null;
    }
}
