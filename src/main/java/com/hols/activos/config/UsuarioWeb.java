package com.hols.activos.config;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serial;
import java.util.Collection;
import java.util.Set;

/**
 * Usuario guardado en la sesión web. Además de lo que pide Spring Security
 * lleva el tenant y los datos que muestra el menú (nombre, rol, empresa),
 * así las vistas no consultan la BD en cada página.
 */
public record UsuarioWeb(
        Integer idUsuario,
        Integer idEmpresaSoporte,
        String email,
        String passwordHash,
        boolean activo,
        String nombres,
        String apellidos,
        String rol,
        String rolNombre,
        String empresa,
        Set<String> permisos) implements UserDetails {

    @Serial
    private static final long serialVersionUID = 1L;

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return permisos.stream().map(SimpleGrantedAuthority::new).toList();
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        return activo;
    }

    public String getNombreCompleto() {
        return nombres + " " + apellidos;
    }

    /** Las dos letras del círculo del menú (ej. SM para Sofía Medina). */
    public String getIniciales() {
        return (inicial(nombres) + inicial(apellidos)).toUpperCase();
    }

    public String getRolNombre() {
        return rolNombre;
    }

    public String getEmpresa() {
        return empresa;
    }

    @Override
    public String toString() {
        return "UsuarioWeb[" + idUsuario + ", " + email + ", " + rol + "]";
    }

    private static String inicial(String texto) {
        return texto == null || texto.isBlank() ? "" : texto.substring(0, 1);
    }
}
