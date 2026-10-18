package com.hols.activos.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** Plan de suscripción mensual (Lean Canvas). equiposMax nulo = sin límite. */
@Entity
@Table(name = "planes")
@Getter
@Setter
@NoArgsConstructor
public class Plan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_plan")
    private Short idPlan;

    @Column(nullable = false, length = 30)
    private String nombre;

    @Column(name = "equipos_min", nullable = false)
    private Integer equiposMin;

    @Column(name = "equipos_max")
    private Integer equiposMax;

    @Column(name = "precio_por_equipo", nullable = false, precision = 6, scale = 2)
    private BigDecimal precioPorEquipo;

    @Column(nullable = false)
    private boolean activo = true;
}
