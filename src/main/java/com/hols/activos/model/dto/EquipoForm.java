package com.hols.activos.model.dto;

import com.hols.activos.model.dto.EquipoDTO.Registro;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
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
 * Datos del formulario "Registrar equipo" (pantalla 05). Thymeleaf lo llena
 * con th:field y Spring lo valida con @Valid; los mensajes se muestran con th:errors.
 */
@Getter
@Setter
@NoArgsConstructor
public class EquipoForm {

    /** Solo sirve para filtrar los modelos en pantalla; lo que se guarda es el modelo. */
    private Short idTipo;

    @NotNull(message = "Elige la marca y el modelo")
    private Integer idModelo;

    @Size(max = 60, message = "Máximo 60 caracteres")
    private String numeroSerie;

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

    public Registro aRegistro() {
        return new Registro(idModelo, numeroSerie, idClientePropietario, especificaciones, fechaCompra,
                costoCompra, fechaFinGarantia, null);
    }
}
