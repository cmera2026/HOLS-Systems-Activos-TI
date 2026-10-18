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
@Table(name = "tipos_equipo")
@Getter
@Setter
@NoArgsConstructor
public class TipoEquipo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_tipo_equipo")
    private Short idTipoEquipo;

    @Column(nullable = false, length = 50)
    private String nombre;

    /** COMPUTO, MOVIL, PERIFERICO, IMPRESION, RED u OTRO. */
    @Column(nullable = false, length = 20)
    private String categoria;

    /** Teclados, mouses y similares se identifican solo por su código EQ y su QR. */
    @Column(name = "requiere_serie", nullable = false)
    private boolean requiereSerie = true;
}
