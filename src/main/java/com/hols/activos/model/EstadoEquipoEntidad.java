package com.hols.activos.model;

import com.hols.activos.constant.EstadoEquipo;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Fila de estados_equipo. Se llama así para no chocar con el enum
 * {@link EstadoEquipo}, que es el que se usa en la lógica.
 */
@Entity
@Table(name = "estados_equipo")
@Getter
@Setter
@NoArgsConstructor
public class EstadoEquipoEntidad {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_estado")
    private Short idEstado;

    @Column(nullable = false, length = 20)
    private String codigo;

    @Column(nullable = false, length = 40)
    private String nombre;

    public boolean es(EstadoEquipo estado) {
        return estado.name().equals(codigo);
    }
}
