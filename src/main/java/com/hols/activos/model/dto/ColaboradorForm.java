package com.hols.activos.model.dto;

import com.hols.activos.model.dto.ClienteDTO.ColaboradorRegistro;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.apache.commons.lang3.StringUtils;

/** Formulario para agregar un colaborador a una empresa cliente. */
@Getter
@Setter
@NoArgsConstructor
public class ColaboradorForm {

    @NotBlank(message = "Escribe el DNI o CE")
    @Pattern(regexp = "^[A-Za-z0-9]{8,15}$", message = "DNI o CE de 8 a 15 caracteres")
    private String numeroDocumento;

    @NotBlank(message = "Escribe los nombres")
    @Size(max = 80, message = "Máximo 80 caracteres")
    private String nombres;

    @NotBlank(message = "Escribe los apellidos")
    @Size(max = 80, message = "Máximo 80 caracteres")
    private String apellidos;

    @Size(max = 80, message = "Máximo 80 caracteres")
    private String cargo;

    @Size(max = 80, message = "Máximo 80 caracteres")
    private String area;

    @Email(message = "Correo no válido")
    @Size(max = 150, message = "Máximo 150 caracteres")
    private String email;

    public ColaboradorRegistro aRegistro() {
        return new ColaboradorRegistro(numeroDocumento, nombres, apellidos, cargo, area,
                StringUtils.trimToNull(email));
    }
}
