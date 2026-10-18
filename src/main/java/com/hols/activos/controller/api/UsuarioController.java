package com.hols.activos.controller.api;

import com.hols.activos.constant.ApiRutas;
import com.hols.activos.constant.Permisos;
import com.hols.activos.model.dto.UsuarioDTO.Edicion;
import com.hols.activos.model.dto.UsuarioDTO.Item;
import com.hols.activos.model.dto.UsuarioDTO.PermisoItem;
import com.hols.activos.model.dto.UsuarioDTO.PermisosRol;
import com.hols.activos.model.dto.UsuarioDTO.Registro;
import com.hols.activos.model.dto.UsuarioDTO.RolItem;
import com.hols.activos.service.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/** Usuarios, roles y permisos (SS-04: CU-16 y CU-17). */
@RestController
public class UsuarioController {

    private final UsuarioService service;

    public UsuarioController(UsuarioService service) {
        this.service = service;
    }

    @GetMapping(ApiRutas.USUARIOS)
    @PreAuthorize(Permisos.USUARIO_GESTIONAR)
    public List<Item> listar() {
        return service.listar();
    }

    @PostMapping(ApiRutas.USUARIOS)
    @PreAuthorize(Permisos.USUARIO_GESTIONAR)
    public ResponseEntity<Item> registrar(@Valid @RequestBody Registro datos) {
        Item creado = service.registrar(datos);
        return ResponseEntity.created(URI.create(ApiRutas.USUARIOS + "/" + creado.idUsuario())).body(creado);
    }

    @PatchMapping(ApiRutas.USUARIOS + "/{id}")
    @PreAuthorize(Permisos.USUARIO_GESTIONAR)
    public Item editar(@PathVariable Integer id, @Valid @RequestBody Edicion datos) {
        return service.editar(id, datos);
    }

    @GetMapping(ApiRutas.ROLES)
    @PreAuthorize(Permisos.USUARIO_GESTIONAR)
    public List<RolItem> roles() {
        return service.roles();
    }

    @GetMapping(ApiRutas.ROLES + "/{id}/permisos")
    @PreAuthorize(Permisos.USUARIO_GESTIONAR)
    public List<PermisoItem> permisosDeRol(@PathVariable Short id) {
        return service.permisosDeRol(id);
    }

    @PutMapping(ApiRutas.ROLES + "/{id}/permisos")
    @PreAuthorize(Permisos.PERMISO_GESTIONAR)
    public List<PermisoItem> asignarPermisos(@PathVariable Short id, @Valid @RequestBody PermisosRol datos) {
        return service.asignarPermisos(id, datos.permisos());
    }
}
