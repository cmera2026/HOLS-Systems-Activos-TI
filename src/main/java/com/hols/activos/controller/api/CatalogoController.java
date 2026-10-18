package com.hols.activos.controller.api;

import com.hols.activos.constant.ApiRutas;
import com.hols.activos.model.dto.CatalogoDTO.EstadoItem;
import com.hols.activos.model.dto.CatalogoDTO.MarcaItem;
import com.hols.activos.model.dto.CatalogoDTO.ModeloItem;
import com.hols.activos.model.dto.CatalogoDTO.TipoDocumentoItem;
import com.hols.activos.model.dto.CatalogoDTO.TipoEquipoItem;
import com.hols.activos.service.CatalogoService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Tablas maestras: cualquier usuario autenticado puede leerlas. */
@RestController
@RequestMapping(ApiRutas.CATALOGOS)
public class CatalogoController {

    private final CatalogoService service;

    public CatalogoController(CatalogoService service) {
        this.service = service;
    }

    @GetMapping("/tipos-equipo")
    public List<TipoEquipoItem> tiposEquipo() {
        return service.tiposEquipo();
    }

    @GetMapping("/marcas")
    public List<MarcaItem> marcas() {
        return service.marcas();
    }

    @GetMapping("/modelos")
    public List<ModeloItem> modelos(@RequestParam(required = false) Short marca,
                                    @RequestParam(required = false) Short tipo) {
        return service.modelos(marca, tipo);
    }

    @GetMapping("/estados")
    public List<EstadoItem> estados() {
        return service.estados();
    }

    @GetMapping("/tipos-documento")
    public List<TipoDocumentoItem> tiposDocumento() {
        return service.tiposDocumento();
    }
}
