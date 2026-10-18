package com.hols.activos.service;

import com.hols.activos.config.SesionUsuario;
import com.hols.activos.config.UsuarioActual;
import com.hols.activos.dao.SesionBdDAO;
import org.springframework.stereotype.Component;

/**
 * Punto único para saber quién opera. Los métodos que escriben llaman a
 * {@link #paraEscritura()} al inicio de su transacción para que la auditoría
 * de la BD registre al usuario y su IP (ver docs/ARQUITECTURA.md).
 */
@Component
public class ContextoOperacion {

    private final SesionUsuario sesion;
    private final SesionBdDAO sesionBd;

    public ContextoOperacion(SesionUsuario sesion, SesionBdDAO sesionBd) {
        this.sesion = sesion;
        this.sesionBd = sesionBd;
    }

    public UsuarioActual usuario() {
        return sesion.actual();
    }

    public Integer empresa() {
        return sesion.actual().idEmpresaSoporte();
    }

    public UsuarioActual paraEscritura() {
        UsuarioActual usuario = sesion.actual();
        sesionBd.identificar(usuario.idUsuario(), usuario.idEmpresaSoporte(), usuario.ip());
        return usuario;
    }
}
