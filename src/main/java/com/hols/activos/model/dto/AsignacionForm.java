package com.hols.activos.model.dto;

import com.hols.activos.model.dto.AsignacionDTO.Registro;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/**
 * Formulario "Nueva asignación" (pantalla 06). La fecha llega de un
 * input datetime-local, que no trae zona: se interpreta como hora de Lima.
 */
@Getter
@Setter
@NoArgsConstructor
public class AsignacionForm {

    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");

    @NotNull(message = "Elige el equipo")
    private Integer idEquipo;

    @NotNull(message = "Elige el cliente destino")
    private Integer idCliente;

    private Integer idColaborador;

    @NotNull(message = "Elige el técnico responsable")
    private Integer idTecnico;

    // Que no sea futura lo revisa AsignacionService con la hora de Lima;
    // @PastOrPresent usaría la zona del servidor (UTC en Railway)
    @NotNull(message = "Indica la fecha y hora de entrega")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime fechaAsignacion;

    @Size(max = 150, message = "Máximo 150 caracteres")
    private String ubicacion;

    @Size(max = 2000, message = "Máximo 2000 caracteres")
    private String observaciones;

    /** Formulario nuevo: la entrega se propone para este momento. */
    public static AsignacionForm para(Integer idEquipo) {
        AsignacionForm form = new AsignacionForm();
        form.setIdEquipo(idEquipo);
        form.setFechaAsignacion(LocalDateTime.now(ZONA_LIMA).truncatedTo(ChronoUnit.MINUTES));
        return form;
    }

    public Registro aRegistro() {
        return new Registro(idEquipo, idCliente, idColaborador, idTecnico,
                fechaAsignacion.atZone(ZONA_LIMA).toOffsetDateTime(), ubicacion, observaciones);
    }
}
