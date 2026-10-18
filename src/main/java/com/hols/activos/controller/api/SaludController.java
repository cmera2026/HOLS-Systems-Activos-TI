package com.hols.activos.controller.api;

import com.hols.activos.constant.ApiRutas;
import com.hols.activos.service.SaludService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class SaludController {

    private final SaludService service;

    public SaludController(SaludService service) {
        this.service = service;
    }

    /** Público, para el healthcheck de Railway. Responde 503 si la BD no está. */
    @GetMapping(ApiRutas.SALUD)
    public ResponseEntity<Map<String, String>> salud() {
        boolean bdOk = service.baseDeDatosDisponible();
        Map<String, String> cuerpo = Map.of("estado", bdOk ? "ok" : "degradado", "bd", bdOk ? "ok" : "error");
        return bdOk ? ResponseEntity.ok(cuerpo) : ResponseEntity.status(503).body(cuerpo);
    }
}
