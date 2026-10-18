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

@Entity
@Table(name = "permisos")
@Getter
@Setter
@NoArgsConstructor
public class Permiso {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_permiso")
    private Short idPermiso;

    @Column(nullable = false, length = 40)
    private String codigo;

    /** Subsistema SS-01 … SS-05 al que pertenece. */
    @Column(nullable = false, length = 10)
    private String modulo;

    @Column(nullable = false, length = 150)
    private String descripcion;
}
