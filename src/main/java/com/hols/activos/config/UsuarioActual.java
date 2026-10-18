package com.hols.activos.config;

/**
 * Quién hace la petición, tal como viene en el JWT.
 * El tenant sale siempre de aquí, nunca del body ni de la URL.
 */
public record UsuarioActual(Integer idUsuario, Integer idEmpresaSoporte, String rol, String ip) {
}
