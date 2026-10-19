package com.hols.activos.model.dto;

import com.hols.activos.model.dto.ClienteDTO.Edicion;
import com.hols.activos.model.dto.ClienteDTO.Item;
import com.hols.activos.model.dto.ClienteDTO.Registro;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.apache.commons.lang3.StringUtils;

/** Formulario de empresa cliente (nuevo y edición). */
@Getter
@Setter
@NoArgsConstructor
public class ClienteForm {

    @NotBlank(message = "Escribe el RUC")
    @Pattern(regexp = "^\\d{11}$", message = "El RUC tiene 11 dígitos")
    private String ruc;

    @NotBlank(message = "Escribe la razón social")
    @Size(max = 150, message = "Máximo 150 caracteres")
    private String razonSocial;

    @Size(max = 120, message = "Máximo 120 caracteres")
    private String contactoNombre;

    @Email(message = "Correo no válido")
    @Size(max = 150, message = "Máximo 150 caracteres")
    private String contactoEmail;

    @Size(max = 20, message = "Máximo 20 caracteres")
    private String telefono;

    @Size(max = 200, message = "Máximo 200 caracteres")
    private String direccion;

    private boolean activo = true;

    public static ClienteForm desde(Item cliente) {
        ClienteForm form = new ClienteForm();
        form.setRuc(cliente.ruc().trim());
        form.setRazonSocial(cliente.razonSocial());
        form.setContactoNombre(cliente.contactoNombre());
        form.setContactoEmail(cliente.contactoEmail());
        form.setTelefono(cliente.telefono());
        form.setDireccion(cliente.direccion());
        form.setActivo(cliente.activo());
        return form;
    }

    public Registro aRegistro() {
        return new Registro(ruc, razonSocial, contactoNombre, vacioANulo(contactoEmail), telefono, direccion);
    }

    /** En el formulario un campo vacío significa "borrarlo", por eso se manda "" y no null. */
    public Edicion aEdicion() {
        return new Edicion(ruc, razonSocial, StringUtils.defaultString(contactoNombre),
                StringUtils.defaultString(contactoEmail), StringUtils.defaultString(telefono),
                StringUtils.defaultString(direccion), activo);
    }

    private static String vacioANulo(String valor) {
        return StringUtils.trimToNull(valor);
    }
}
