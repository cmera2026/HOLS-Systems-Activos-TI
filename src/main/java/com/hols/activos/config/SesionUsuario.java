package com.hols.activos.config;

/**
 * Da acceso al usuario autenticado. Es interfaz para que los servicios
 * no dependan de Spring Security y se puedan probar con un mock.
 */
public interface SesionUsuario {

    UsuarioActual actual();
}
