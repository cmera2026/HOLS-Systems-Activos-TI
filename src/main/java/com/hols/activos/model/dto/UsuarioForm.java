package com.hols.activos.model.dto;

import com.hols.activos.model.dto.UsuarioDTO.Edicion;
import com.hols.activos.model.dto.UsuarioDTO.Item;
import com.hols.activos.model.dto.UsuarioDTO.Registro;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.apache.commons.lang3.StringUtils;

/**
 * Formulario de usuario (nuevo y edición). La contraseña es obligatoria
 * solo al crear; al editar, si se deja vacía no se cambia.
 */
@Getter
@Setter
@NoArgsConstructor
public class UsuarioForm {

    @NotBlank(message = "Escribe los nombres")
    @Size(max = 80, message = "Máximo 80 caracteres")
    private String nombres;

    @NotBlank(message = "Escribe los apellidos")
    @Size(max = 80, message = "Máximo 80 caracteres")
    private String apellidos;

    @NotBlank(message = "Escribe el correo")
    @Email(message = "Correo no válido")
    @Size(max = 150, message = "Máximo 150 caracteres")
    private String email;

    // Mismo límite que bcrypt: más de 72 bytes se ignoran
    @Size(max = 72, message = "Máximo 72 caracteres")
    private String password;

    @NotBlank(message = "Elige el rol")
    private String rol;

    private boolean activo = true;

    public static UsuarioForm desde(Item usuario) {
        UsuarioForm form = new UsuarioForm();
        form.setNombres(usuario.nombres());
        form.setApellidos(usuario.apellidos());
        form.setEmail(usuario.email());
        form.setRol(usuario.rol());
        form.setActivo(usuario.activo());
        return form;
    }

    public boolean tienePassword() {
        return StringUtils.isNotBlank(password);
    }

    public Registro aRegistro() {
        return new Registro(nombres, apellidos, email, password, rol);
    }

    public Edicion aEdicion() {
        return new Edicion(nombres, apellidos, email, tienePassword() ? password : null, rol, activo);
    }
}
