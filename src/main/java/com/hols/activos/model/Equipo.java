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
import org.hibernate.annotations.Generated;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Activo TI. Varias columnas las maneja la BD y aquí son de solo lectura:
 * <ul>
 *   <li>codigo_activo: lo arma el trigger fn_equipos_before (EQ-000001).</li>
 *   <li>id_estado: solo cambia por asignación, devolución o fn_cambiar_estado_equipo,
 *       así queda siempre en el historial.</li>
 * </ul>
 */
@Entity
@Table(name = "equipos")
@DynamicUpdate
@Getter
@Setter
@NoArgsConstructor
public class Equipo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_equipo")
    private Integer idEquipo;

    @Column(name = "id_empresa_soporte", nullable = false, updatable = false)
    private Integer idEmpresaSoporte;

    // NULL = stock propio de la empresa de soporte
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_cliente_propietario")
    private EmpresaCliente clientePropietario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_modelo")
    private Modelo modelo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_estado", updatable = false)
    private EstadoEquipoEntidad estado;

    @Generated
    @Column(name = "codigo_activo", insertable = false, updatable = false)
    private String codigoActivo;

    @Column(name = "numero_serie", length = 60)
    private String numeroSerie;

    @Column(name = "codigo_qr", nullable = false, updatable = false)
    private UUID codigoQr;

    @Column(columnDefinition = "text")
    private String especificaciones;

    @Column(name = "fecha_compra")
    private LocalDate fechaCompra;

    @Column(name = "costo_compra", precision = 10, scale = 2)
    private BigDecimal costoCompra;

    @Column(name = "fecha_fin_garantia")
    private LocalDate fechaFinGarantia;

    @Column(columnDefinition = "text")
    private String observaciones;

    @Column(name = "id_usuario_registro", nullable = false, updatable = false)
    private Integer idUsuarioRegistro;

    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private OffsetDateTime updatedAt;

    public boolean perteneceA(Integer idEmpresa) {
        return idEmpresaSoporte != null && idEmpresaSoporte.equals(idEmpresa);
    }
}
