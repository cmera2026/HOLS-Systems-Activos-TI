package com.hols.activos.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Vista v_inventario_equipos: el equipo ya resuelto con su modelo, estado y
 * asignación vigente. Es la base del buscador, la ficha QR y el reporte de inventario.
 */
@Entity
@Immutable
@Table(name = "v_inventario_equipos")
@Getter
@NoArgsConstructor
public class InventarioEquipo {

    @Id
    @Column(name = "id_equipo")
    private Integer idEquipo;

    @Column(name = "id_empresa_soporte")
    private Integer idEmpresaSoporte;

    @Column(name = "codigo_activo")
    private String codigoActivo;

    @Column(name = "codigo_qr")
    private UUID codigoQr;

    @Column(name = "numero_serie")
    private String numeroSerie;

    @Column(name = "tipo_equipo")
    private String tipoEquipo;

    @Column(name = "categoria_equipo")
    private String categoriaEquipo;

    @Column
    private String marca;

    @Column
    private String modelo;

    @Column
    private String estado;

    @Column(name = "cliente_propietario")
    private String clientePropietario;

    @Column(name = "cliente_asignado")
    private String clienteAsignado;

    @Column(name = "colaborador_asignado")
    private String colaboradorAsignado;

    @Column(name = "tecnico_responsable")
    private String tecnicoResponsable;

    @Column
    private String ubicacion;

    @Column(name = "fecha_asignacion")
    private OffsetDateTime fechaAsignacion;

    @Column(name = "fecha_fin_garantia")
    private LocalDate fechaFinGarantia;

    @Column(name = "garantia_vigente")
    private Boolean garantiaVigente;
}
