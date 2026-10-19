package com.hols.activos.model.dto;

import com.hols.activos.model.dto.EquipoDTO.Edicion;
import com.hols.activos.model.dto.EquipoDTO.Ficha;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Formulario "Editar equipo". Es aparte de {@link EquipoForm} porque aquí no
 * se elige modelo ni serie: identifican al equipo y no se cambian.
 */
@Getter
@Setter
@NoArgsConstructor
public class EquipoEdicionForm {

    /** 0 = stock propio de la empresa de soporte. */
    private Integer idClientePropietario;

    @Size(max = 2000, message = "Máximo 2000 caracteres")
    private String especificaciones;

    @PastOrPresent(message = "No puede ser una fecha futura")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fechaCompra;

    @PositiveOrZero(message = "No puede ser negativo")
    @Digits(integer = 8, fraction = 2, message = "Hasta 2 decimales")
    private BigDecimal costoCompra;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fechaFinGarantia;

    @Size(max = 2000, message = "Máximo 2000 caracteres")
    private String observaciones;

    public static EquipoEdicionForm desde(Ficha ficha) {
        EquipoEdicionForm form = new EquipoEdicionForm();
        form.setIdClientePropietario(ficha.idClientePropietario() == null ? 0 : ficha.idClientePropietario());
        form.setEspecificaciones(ficha.especificaciones());
        form.setFechaCompra(ficha.fechaCompra());
        form.setCostoCompra(ficha.costoCompra());
        form.setFechaFinGarantia(ficha.fechaFinGarantia());
        form.setObservaciones(ficha.observaciones());
        return form;
    }

    /** Los textos vacíos se mandan como "" para que el servicio los borre. */
    public Edicion aEdicion() {
        return new Edicion(idClientePropietario == null ? 0 : idClientePropietario,
                especificaciones == null ? "" : especificaciones, fechaCompra, costoCompra, fechaFinGarantia,
                observaciones == null ? "" : observaciones);
    }
}
