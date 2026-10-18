package com.hols.activos.controller.api;

import com.hols.activos.constant.ApiRutas;
import com.hols.activos.constant.Permisos;
import com.hols.activos.model.dto.ClienteDTO.ColaboradorItem;
import com.hols.activos.model.dto.ClienteDTO.ColaboradorRegistro;
import com.hols.activos.model.dto.ClienteDTO.Edicion;
import com.hols.activos.model.dto.ClienteDTO.Item;
import com.hols.activos.model.dto.ClienteDTO.Registro;
import com.hols.activos.service.ClienteService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping(ApiRutas.CLIENTES)
public class ClienteController {

    private final ClienteService service;

    public ClienteController(ClienteService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(Permisos.CLIENTE_VER)
    public List<Item> listar() {
        return service.listar();
    }

    @GetMapping("/{id}")
    @PreAuthorize(Permisos.CLIENTE_VER)
    public Item obtener(@PathVariable Integer id) {
        return service.obtener(id);
    }

    @PostMapping
    @PreAuthorize(Permisos.CLIENTE_GESTIONAR)
    public ResponseEntity<Item> registrar(@Valid @RequestBody Registro datos) {
        Item creado = service.registrar(datos);
        return ResponseEntity.created(URI.create(ApiRutas.CLIENTES + "/" + creado.idCliente())).body(creado);
    }

    @PatchMapping("/{id}")
    @PreAuthorize(Permisos.CLIENTE_GESTIONAR)
    public Item editar(@PathVariable Integer id, @Valid @RequestBody Edicion datos) {
        return service.editar(id, datos);
    }

    @GetMapping("/{id}/colaboradores")
    @PreAuthorize(Permisos.COLABORADOR_VER)
    public List<ColaboradorItem> colaboradores(@PathVariable Integer id) {
        return service.colaboradores(id);
    }

    @PostMapping("/{id}/colaboradores")
    @PreAuthorize(Permisos.CLIENTE_GESTIONAR)
    public ResponseEntity<ColaboradorItem> registrarColaborador(@PathVariable Integer id,
                                                                @Valid @RequestBody ColaboradorRegistro datos) {
        ColaboradorItem creado = service.registrarColaborador(id, datos);
        return ResponseEntity.status(HttpStatus.CREATED).body(creado);
    }
}
