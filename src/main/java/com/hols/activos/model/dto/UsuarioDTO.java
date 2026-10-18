package com.hols.activos.model.dto;

import com.hols.activos.model.Permiso;
import com.hols.activos.model.Rol;
import com.hols.activos.model.Usuario;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class UsuarioDTO {

    private UsuarioDTO() {
    }

    /** La contraseña llega una sola vez en texto (por HTTPS) y se guarda como hash. */
    public record Registro(
            @NotBlank @Size(max = 80) String nombres,
            @NotBlank @Size(max = 80) String apellidos,
            @NotBlank @Email @Size(max = 150) String email,
            @NotBlank @Size(min = 8, max = 72) String password,
            @NotBlank String rol) {

        @Override
        public String toString() {
            return "Registro[email=" + email + ", rol=" + rol + "]";
        }
    }

    public record Edicion(
            @Size(max = 80) String nombres,
            @Size(max = 80) String apellidos,
            @Email @Size(max = 150) String email,
            @Size(min = 8, max = 72) String password,
            String rol,
            Boolean activo) {

        @Override
        public String toString() {
            return "Edicion[email=" + email + ", rol=" + rol + ", activo=" + activo + "]";
        }
    }

    /** Nunca incluye password_hash. */
    public record Item(
            Integer idUsuario,
            String nombres,
            String apellidos,
            String email,
            String rol,
            String rolNombre,
            boolean activo,
            OffsetDateTime ultimoAcceso) {

        public static Item desde(Usuario u) {
            return new Item(u.getIdUsuario(), u.getNombres(), u.getApellidos(), u.getEmail(),
                    u.getRol().getCodigo(), u.getRol().getNombre(), u.isActivo(), u.getUltimoAcceso());
        }
    }

    public record RolItem(Short idRol, String codigo, String nombre, String descripcion) {

        public static RolItem desde(Rol r) {
            return new RolItem(r.getIdRol(), r.getCodigo(), r.getNombre(), r.getDescripcion());
        }
    }

    public record PermisoItem(String codigo, String modulo, String descripcion) {

        public static PermisoItem desde(Permiso p) {
            return new PermisoItem(p.getCodigo(), p.getModulo(), p.getDescripcion());
        }
    }

    public record PermisosRol(@NotNull List<@NotBlank String> permisos) {
    }

    /** Permisos (filas) contra roles (columnas); "asignados" va por código de rol. */
    public record MatrizPermisos(List<RolItem> roles, List<PermisoItem> permisos,
                                 Map<String, Set<String>> asignados) {

        public boolean tiene(String rol, String permiso) {
            return asignados.getOrDefault(rol, Set.of()).contains(permiso);
        }
    }
}
