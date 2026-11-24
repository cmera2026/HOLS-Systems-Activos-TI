package com.hols.activos.service;

import com.hols.activos.config.UsuarioWeb;
import com.hols.activos.dao.EmpresaSoporteDAO;
import com.hols.activos.dao.UsuarioDAO;
import com.hols.activos.model.Usuario;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Carga el usuario para el login de las páginas web (formulario).
 * Spring Security compara la contraseña con BCrypt y rechaza a los inactivos.
 * Si el correo está bloqueado por intentos fallidos, ni se carga el usuario.
 */
@Service
@Transactional(readOnly = true)
public class UsuarioWebService implements UserDetailsService {

    private final UsuarioDAO usuarioDAO;
    private final EmpresaSoporteDAO empresaDAO;
    private final IntentosLoginService intentos;

    public UsuarioWebService(UsuarioDAO usuarioDAO, EmpresaSoporteDAO empresaDAO, IntentosLoginService intentos) {
        this.usuarioDAO = usuarioDAO;
        this.empresaDAO = empresaDAO;
        this.intentos = intentos;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        if (intentos.bloqueoRestante(email).isPresent()) {
            throw new LockedException("Correo bloqueado por intentos fallidos.");
        }
        Usuario usuario = usuarioDAO.buscarParaLogin(email.trim())
                .orElseThrow(() -> new UsernameNotFoundException("Correo o contraseña incorrectos."));
        String empresa = empresaDAO.findById(usuario.getIdEmpresaSoporte())
                .map(e -> e.getRazonSocial())
                .orElse("");
        return new UsuarioWeb(
                usuario.getIdUsuario(),
                usuario.getIdEmpresaSoporte(),
                usuario.getEmail(),
                usuario.getPasswordHash(),
                usuario.isActivo(),
                usuario.getNombres(),
                usuario.getApellidos(),
                usuario.getRol().getCodigo(),
                usuario.getRol().getNombre(),
                empresa,
                usuario.getRol().codigosDePermisos());
    }
}
