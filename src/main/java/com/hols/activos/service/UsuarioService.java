package com.hols.activos.service;

import com.hols.activos.config.UsuarioActual;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.constant.RolCodigo;
import com.hols.activos.dao.PermisoDAO;
import com.hols.activos.dao.RolDAO;
import com.hols.activos.dao.UsuarioDAO;
import com.hols.activos.exception.ConflictoException;
import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.exception.ReglaNegocioException;
import com.hols.activos.model.Permiso;
import com.hols.activos.model.Rol;
import com.hols.activos.model.Usuario;
import com.hols.activos.model.dto.UsuarioDTO.Edicion;
import com.hols.activos.model.dto.UsuarioDTO.Item;
import com.hols.activos.model.dto.UsuarioDTO.MatrizPermisos;
import com.hols.activos.model.dto.UsuarioDTO.PermisoItem;
import com.hols.activos.model.dto.UsuarioDTO.Registro;
import com.hols.activos.model.dto.UsuarioDTO.RolItem;
import com.hols.activos.util.PoliticaPassword;
import com.hols.activos.util.Textos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Usuarios, roles y permisos (SS-04: CU-16 y CU-17).
 */
@Service
@Transactional
public class UsuarioService {

    private static final Logger log = LoggerFactory.getLogger(UsuarioService.class);
    private static final String RECURSO = "Usuario";
    private static final Set<String> PERMISOS_DEL_ADMIN = Set.of("USUARIO_GESTIONAR", "PERMISO_GESTIONAR");

    private final UsuarioDAO usuarioDAO;
    private final RolDAO rolDAO;
    private final PermisoDAO permisoDAO;
    private final PasswordEncoder passwordEncoder;
    private final ContextoOperacion contexto;

    public UsuarioService(UsuarioDAO usuarioDAO, RolDAO rolDAO, PermisoDAO permisoDAO,
                          PasswordEncoder passwordEncoder, ContextoOperacion contexto) {
        this.usuarioDAO = usuarioDAO;
        this.rolDAO = rolDAO;
        this.permisoDAO = permisoDAO;
        this.passwordEncoder = passwordEncoder;
        this.contexto = contexto;
    }

    @Transactional(readOnly = true)
    public List<Item> listar() {
        return usuarioDAO.findByIdEmpresaSoporteOrderByApellidosAscNombresAsc(contexto.empresa()).stream()
                .map(Item::desde)
                .toList();
    }

    /** Técnicos que pueden quedar como responsables de una asignación. */
    @Transactional(readOnly = true)
    public List<Item> tecnicosActivos() {
        return usuarioDAO.findByIdEmpresaSoporteOrderByApellidosAscNombresAsc(contexto.empresa()).stream()
                .filter(u -> u.isActivo() && RolCodigo.TECNICO.name().equals(u.getRol().getCodigo()))
                .map(Item::desde)
                .toList();
    }

    public Item registrar(Registro datos) {
        UsuarioActual actual = contexto.paraEscritura();
        String email = emailValido(datos.email());
        if (usuarioDAO.existsByEmailIgnoreCase(email)) {
            throw new ConflictoException(CodigoError.EMAIL_DUPLICADO, "El correo " + email + " ya está en uso.", "email");
        }

        Usuario usuario = new Usuario();
        usuario.setIdEmpresaSoporte(actual.idEmpresaSoporte());
        usuario.setRol(rolPorCodigo(datos.rol()));
        usuario.setNombres(Textos.nombre(datos.nombres()));
        usuario.setApellidos(Textos.nombre(datos.apellidos()));
        usuario.setEmail(email);
        exigirPasswordSegura(datos.password(), email);
        usuario.setPasswordHash(passwordEncoder.encode(datos.password()));

        Usuario guardado = usuarioDAO.saveAndFlush(usuario);
        log.info("Usuario {} creado con rol {} por el usuario {}",
                guardado.getIdUsuario(), guardado.getRol().getCodigo(), actual.idUsuario());
        return Item.desde(guardado);
    }

    public Item editar(Integer idUsuario, Edicion datos) {
        UsuarioActual actual = contexto.paraEscritura();
        Usuario usuario = usuarioDAO.findByIdUsuarioAndIdEmpresaSoporte(idUsuario, actual.idEmpresaSoporte())
                .orElseThrow(() -> new RecursoNoEncontradoException(RECURSO, idUsuario));
        boolean esElMismo = idUsuario.equals(actual.idUsuario());

        if (Textos.nombre(datos.nombres()) != null) {
            usuario.setNombres(Textos.nombre(datos.nombres()));
        }
        if (Textos.nombre(datos.apellidos()) != null) {
            usuario.setApellidos(Textos.nombre(datos.apellidos()));
        }
        if (datos.email() != null) {
            String email = emailValido(datos.email());
            if (usuarioDAO.existsByEmailIgnoreCaseAndIdUsuarioNot(email, idUsuario)) {
                throw new ConflictoException(CodigoError.EMAIL_DUPLICADO, "El correo " + email + " ya está en uso.", "email");
            }
            usuario.setEmail(email);
        }
        if (datos.rol() != null) {
            // Evita que el administrador se quite a sí mismo el acceso a esta pantalla
            if (esElMismo && !datos.rol().equalsIgnoreCase(usuario.getRol().getCodigo())) {
                throw new ReglaNegocioException("No puede cambiar su propio rol.");
            }
            usuario.setRol(rolPorCodigo(datos.rol()));
        }
        if (datos.activo() != null) {
            if (esElMismo && !datos.activo()) {
                throw new ReglaNegocioException("No puede desactivar su propio usuario.");
            }
            usuario.setActivo(datos.activo());
        }
        if (datos.password() != null) {
            exigirPasswordSegura(datos.password(), usuario.getEmail());
            usuario.setPasswordHash(passwordEncoder.encode(datos.password()));
        }

        usuarioDAO.saveAndFlush(usuario);
        log.info("Usuario {} editado por el usuario {}", idUsuario, actual.idUsuario());
        return Item.desde(usuario);
    }

    @Transactional(readOnly = true)
    public List<RolItem> roles() {
        return rolDAO.findAllByOrderByIdRol().stream().map(RolItem::desde).toList();
    }

    @Transactional(readOnly = true)
    public List<PermisoItem> permisosDeRol(Short idRol) {
        return ordenados(rolConPermisos(idRol).getPermisos());
    }

    /**
     * CU-17. Reemplaza los permisos del rol. Los usuarios ven el cambio al
     * renovar su token (máximo 30 minutos).
     */
    public List<PermisoItem> asignarPermisos(Short idRol, List<String> codigos) {
        UsuarioActual actual = contexto.paraEscritura();
        Rol rol = rolConPermisos(idRol);
        Set<String> pedidos = codigos.stream().map(c -> c.trim().toUpperCase()).collect(Collectors.toSet());
        if (RolCodigo.ADMINISTRADOR.name().equals(rol.getCodigo()) && !pedidos.containsAll(PERMISOS_DEL_ADMIN)) {
            throw new ReglaNegocioException("El Administrador debe conservar " + PERMISOS_DEL_ADMIN
                    + "; si no, nadie podría volver a gestionar usuarios ni permisos.");
        }
        List<Permiso> encontrados = permisoDAO.findByCodigoIn(pedidos);
        if (encontrados.size() != pedidos.size()) {
            Set<String> faltantes = new HashSet<>(pedidos);
            encontrados.forEach(p -> faltantes.remove(p.getCodigo()));
            throw new ReglaNegocioException(CodigoError.DATOS_INVALIDOS, "Permisos inexistentes: " + faltantes);
        }

        rol.getPermisos().clear();
        rol.getPermisos().addAll(encontrados);
        rolDAO.saveAndFlush(rol);
        log.info("Permisos del rol {} actualizados por el usuario {}: {}", rol.getCodigo(), actual.idUsuario(), pedidos);
        return ordenados(rol.getPermisos());
    }

    /**
     * Guarda la matriz completa en una sola transacción: si un rol no pasa la
     * validación no se guarda ninguno. Un rol que no viene queda sin permisos.
     */
    public void guardarMatriz(Map<String, Set<String>> permisosPorRol) {
        for (Rol rol : rolDAO.findConPermisosByOrderByIdRol()) {
            asignarPermisos(rol.getIdRol(), List.copyOf(permisosPorRol.getOrDefault(rol.getCodigo(), Set.of())));
        }
    }

    @Transactional(readOnly = true)
    public Item obtener(Integer idUsuario) {
        return usuarioDAO.findByIdUsuarioAndIdEmpresaSoporte(idUsuario, contexto.empresa())
                .map(Item::desde)
                .orElseThrow(() -> new RecursoNoEncontradoException(RECURSO, idUsuario));
    }

    /** Matriz de la pantalla 09: todos los permisos contra todos los roles (tabla rol_permiso). */
    @Transactional(readOnly = true)
    public MatrizPermisos matrizPermisos() {
        List<Rol> roles = rolDAO.findConPermisosByOrderByIdRol();
        List<PermisoItem> permisos = permisoDAO.findAll().stream()
                .sorted(Comparator.comparing(Permiso::getModulo).thenComparing(Permiso::getIdPermiso))
                .map(PermisoItem::desde)
                .toList();
        Map<String, Set<String>> asignados = roles.stream()
                .collect(Collectors.toMap(Rol::getCodigo, Rol::codigosDePermisos));
        return new MatrizPermisos(roles.stream().map(RolItem::desde).toList(), permisos, asignados);
    }

    private Rol rolConPermisos(Short idRol) {
        return rolDAO.findConPermisosByIdRol(idRol)
                .orElseThrow(() -> new RecursoNoEncontradoException("Rol", idRol));
    }

    private Rol rolPorCodigo(String codigo) {
        return rolDAO.findByCodigo(codigo.trim().toUpperCase())
                .orElseThrow(() -> new ReglaNegocioException(CodigoError.DATOS_INVALIDOS, "El rol " + codigo + " no existe."));
    }

    private static String emailValido(String valor) {
        String email = Textos.email(valor);
        if (!Textos.emailValido(email)) {
            throw new ReglaNegocioException(CodigoError.DATOS_INVALIDOS, "El correo " + valor + " no es válido.");
        }
        return email;
    }

    private static List<PermisoItem> ordenados(Set<Permiso> permisos) {
        return permisos.stream()
                .sorted(Comparator.comparing(Permiso::getModulo).thenComparing(Permiso::getCodigo))
                .map(PermisoItem::desde)
                .toList();
    }

    private static void exigirPasswordSegura(String password, String email) {
        String problema = PoliticaPassword.problema(password, email);
        if (problema != null) {
            throw new ReglaNegocioException(CodigoError.PASSWORD_DEBIL, "Contraseña débil: " + problema);
        }
    }
}
