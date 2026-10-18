package com.hols.activos.model.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class AuthDTO {

    private AuthDTO() {
    }

    public record Login(
            @NotBlank @Email @Size(max = 150) String email,
            @NotBlank @Size(max = 72) String password) {

        // Nunca imprimir la contraseña, ni en logs ni en excepciones
        @Override
        public String toString() {
            return "Login[email=" + email + "]";
        }
    }

    public record Sesion(String token, int expiraEnMin, UsuarioSesion usuario) {
    }

    public record UsuarioSesion(
            Integer idUsuario,
            String nombres,
            String apellidos,
            String email,
            String rol,
            Empresa empresa,
            List<String> permisos) {
    }

    public record Empresa(Integer idEmpresaSoporte, String razonSocial) {
    }
}
