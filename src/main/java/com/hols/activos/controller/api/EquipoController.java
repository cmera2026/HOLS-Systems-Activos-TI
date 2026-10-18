package com.hols.activos.controller.api;

import com.hols.activos.constant.ApiRutas;
import com.hols.activos.constant.Permisos;
import com.hols.activos.model.dto.EquipoDTO.CambioEstado;
import com.hols.activos.model.dto.EquipoDTO.Creado;
import com.hols.activos.model.dto.EquipoDTO.DocumentoItem;
import com.hols.activos.model.dto.EquipoDTO.Edicion;
import com.hols.activos.model.dto.EquipoDTO.EstadoActual;
import com.hols.activos.model.dto.EquipoDTO.Ficha;
import com.hols.activos.model.dto.EquipoDTO.MovimientoItem;
import com.hols.activos.model.dto.EquipoDTO.Registro;
import com.hols.activos.model.dto.EquipoDTO.Resumen;
import com.hols.activos.model.dto.DocumentoDTO.ArchivoEntrante;
import com.hols.activos.model.dto.DocumentoDTO.Subida;
import com.hols.activos.model.dto.PaginaRespuesta;
import com.hols.activos.service.DocumentoService;
import com.hols.activos.service.EquipoConsultaService;
import com.hols.activos.service.EquipoService;
import com.hols.activos.service.QrService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/** Equipos (SS-01): CU-01 a CU-06, CU-10 y CU-11. */
@RestController
@RequestMapping(ApiRutas.EQUIPOS)
public class EquipoController {

    private final EquipoService service;
    private final EquipoConsultaService consultas;
    private final QrService qrService;
    private final DocumentoService documentoService;

    public EquipoController(EquipoService service, EquipoConsultaService consultas, QrService qrService,
                            DocumentoService documentoService) {
        this.service = service;
        this.consultas = consultas;
        this.qrService = qrService;
        this.documentoService = documentoService;
    }

    @GetMapping
    @PreAuthorize(Permisos.EQUIPO_VER)
    public PaginaRespuesta<Resumen> buscar(@RequestParam(required = false) String q,
                                           @RequestParam(required = false) String estado,
                                           @RequestParam(required = false) Short tipo,
                                           @RequestParam(required = false) Integer cliente,
                                           @RequestParam(defaultValue = "1") int pagina) {
        return consultas.buscar(q, estado, tipo, cliente, pagina);
    }

    @GetMapping("/{id}")
    @PreAuthorize(Permisos.EQUIPO_VER)
    public Ficha ficha(@PathVariable Integer id) {
        return consultas.ficha(id);
    }

    @GetMapping("/qr/{codigoQr}")
    @PreAuthorize(Permisos.EQUIPO_VER)
    public Ficha fichaPorQr(@PathVariable UUID codigoQr) {
        return consultas.fichaPorQr(codigoQr);
    }

    @PostMapping
    @PreAuthorize(Permisos.EQUIPO_CREAR)
    public ResponseEntity<Creado> registrar(@Valid @RequestBody Registro datos) {
        Creado creado = service.registrar(datos);
        return ResponseEntity.created(URI.create(ApiRutas.EQUIPOS + "/" + creado.idEquipo())).body(creado);
    }

    @PatchMapping("/{id}")
    @PreAuthorize(Permisos.EQUIPO_EDITAR)
    public Ficha editar(@PathVariable Integer id, @Valid @RequestBody Edicion datos) {
        service.editar(id, datos);
        return consultas.ficha(id);
    }

    @PostMapping("/{id}/estado")
    @PreAuthorize(Permisos.EQUIPO_ESTADO)
    public EstadoActual cambiarEstado(@PathVariable Integer id, @Valid @RequestBody CambioEstado datos) {
        return service.cambiarEstado(id, datos);
    }

    @GetMapping("/{id}/historial")
    @PreAuthorize(Permisos.HISTORIAL_VER)
    public List<MovimientoItem> historial(@PathVariable Integer id) {
        return consultas.historial(id);
    }

    @GetMapping("/{id}/documentos")
    @PreAuthorize(Permisos.DOC_VER)
    public List<DocumentoItem> documentos(@PathVariable Integer id) {
        return consultas.documentos(id);
    }

    /** CU-04: imagen para imprimir la etiqueta. El QR no cambia, así que se puede cachear. */
    @GetMapping(value = "/{id}/qr.png", produces = MediaType.IMAGE_PNG_VALUE)
    @PreAuthorize(Permisos.QR_GENERAR)
    public ResponseEntity<byte[]> qr(@PathVariable Integer id,
                                     @RequestParam(defaultValue = "300") int tamano) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePrivate())
                .body(qrService.etiqueta(id, tamano));
    }

    /** CU-05: multipart con el archivo (PDF, JPG o PNG de hasta 10 MB) y sus datos. */
    @PostMapping(value = "/{id}/documentos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(Permisos.DOC_SUBIR)
    public ResponseEntity<DocumentoItem> subirDocumento(
            @PathVariable Integer id,
            @RequestPart("archivo") MultipartFile archivo,
            @RequestParam("id_tipo_documento") Short idTipoDocumento,
            @RequestParam(value = "id_asignacion", required = false) Integer idAsignacion,
            @RequestParam(value = "descripcion", required = false) String descripcion) throws IOException {
        DocumentoItem creado = documentoService.subir(id,
                new Subida(idTipoDocumento, idAsignacion, descripcion),
                new ArchivoEntrante(archivo.getOriginalFilename(), archivo.getBytes()));
        return ResponseEntity.status(HttpStatus.CREATED).body(creado);
    }
}
