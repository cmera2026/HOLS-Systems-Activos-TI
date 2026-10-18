package com.hols.activos.controller.api;

import com.hols.activos.config.JwtService;
import com.hols.activos.config.SecurityConfig;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.exception.ConflictoException;
import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.model.dto.EquipoDTO.Creado;
import com.hols.activos.model.dto.EquipoDTO.Registro;
import com.hols.activos.model.dto.DocumentoDTO.ArchivoEntrante;
import com.hols.activos.model.dto.DocumentoDTO.Subida;
import com.hols.activos.model.dto.EquipoDTO.DocumentoItem;
import com.hols.activos.service.DocumentoService;
import com.hols.activos.service.EquipoConsultaService;
import com.hols.activos.service.EquipoService;
import com.hols.activos.service.QrService;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Prueba la capa web con la seguridad real: JWT, permisos por endpoint,
 * validación del body y formato de errores.
 */
@WebMvcTest(EquipoController.class)
@Import({SecurityConfig.class, JwtService.class})
class EquipoControllerTest {

    private static final String JSON_EQUIPO = """
            {
              "id_modelo": 1,
              "numero_serie": "DL5440-0011",
              "fecha_compra": "2026-09-25",
              "costo_compra": 3899.90
            }
            """;

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private EquipoService service;
    @MockitoBean
    private EquipoConsultaService consultas;
    @MockitoBean
    private QrService qrService;
    @MockitoBean
    private DocumentoService documentoService;

    private static SimpleGrantedAuthority permiso(String codigo) {
        return new SimpleGrantedAuthority(codigo);
    }

    @Test
    void sinTokenResponde401ConElFormatoDeError() throws Exception {
        mvc.perform(get("/api/v1/equipos"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.NO_AUTENTICADO));
    }

    @Test
    void sinElPermisoResponde403() throws Exception {
        mvc.perform(post("/api/v1/equipos")
                        .with(jwt().authorities(permiso("EQUIPO_VER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON_EQUIPO))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.SIN_PERMISO));
        verify(service, never()).registrar(any());
    }

    @Test
    void registrarDevuelve201ConLocationYJsonEnSnakeCase() throws Exception {
        UUID qr = UUID.fromString("7f3c2a9e-51d0-4b6e-9c1a-2e8d04f6b3a1");
        when(service.registrar(any(Registro.class))).thenReturn(new Creado(11, "EQ-000011", qr, "DISPONIBLE"));

        mvc.perform(post("/api/v1/equipos")
                        .with(jwt().authorities(permiso("EQUIPO_CREAR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON_EQUIPO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/equipos/11"))
                .andExpect(jsonPath("$.id_equipo").value(11))
                .andExpect(jsonPath("$.codigo_activo").value("EQ-000011"))
                .andExpect(jsonPath("$.codigo_qr").value(qr.toString()));
    }

    @Test
    void validaElBodyEIndicaElCampoEnSnakeCase() throws Exception {
        mvc.perform(post("/api/v1/equipos")
                        .with(jwt().authorities(permiso("EQUIPO_CREAR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numero_serie\": \"X\", \"costo_compra\": -5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.DATOS_INVALIDOS))
                .andExpect(jsonPath("$.error.detalle.campos.id_modelo").exists())
                .andExpect(jsonPath("$.error.detalle.campos.costo_compra").exists());
    }

    @Test
    void serieDuplicadaResponde409() throws Exception {
        when(service.registrar(any(Registro.class))).thenThrow(new ConflictoException(CodigoError.SERIE_DUPLICADA,
                "Esa serie ya está registrada como EQ-000001.", "numero_serie"));

        mvc.perform(post("/api/v1/equipos")
                        .with(jwt().authorities(permiso("EQUIPO_CREAR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON_EQUIPO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.SERIE_DUPLICADA))
                .andExpect(jsonPath("$.error.detalle.campo").value("numero_serie"));
    }

    @Test
    void equipoDeOtraEmpresaResponde404() throws Exception {
        when(consultas.ficha(99)).thenThrow(new RecursoNoEncontradoException("Equipo", 99));

        mvc.perform(get("/api/v1/equipos/99").with(jwt().authorities(permiso("EQUIPO_VER"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.NO_ENCONTRADO));
    }

    @Test
    void qrDevuelveUnaImagenPng() throws Exception {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G'};
        when(qrService.etiqueta(5, 300)).thenReturn(png);

        mvc.perform(get("/api/v1/equipos/5/qr.png").with(jwt().authorities(permiso("QR_GENERAR"))))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(content().bytes(png));
    }

    @Test
    void subirDocumentoRecibeMultipartConCamposEnSnakeCase() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile("archivo", "factura.pdf", "application/pdf",
                "%PDF-1.7 prueba".getBytes());
        when(documentoService.subir(eq(5), any(Subida.class), any(ArchivoEntrante.class)))
                .thenReturn(new DocumentoItem(10, "FACTURA", "factura.pdf", "application/pdf", 15, null, null, null));

        mvc.perform(multipart("/api/v1/equipos/5/documentos")
                        .file(archivo)
                        .param("id_tipo_documento", "3")
                        .param("descripcion", "Factura de compra")
                        .with(jwt().authorities(permiso("DOC_SUBIR"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id_documento").value(10));

        ArgumentCaptor<Subida> subida = ArgumentCaptor.forClass(Subida.class);
        verify(documentoService).subir(eq(5), subida.capture(), any(ArchivoEntrante.class));
        assertEquals((short) 3, subida.getValue().idTipoDocumento());
        assertEquals("Factura de compra", subida.getValue().descripcion());
    }

    @Test
    void subirDocumentoSinPermisoResponde403() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile("archivo", "f.pdf", "application/pdf", "%PDF-".getBytes());

        mvc.perform(multipart("/api/v1/equipos/5/documentos")
                        .file(archivo)
                        .param("id_tipo_documento", "3")
                        .with(jwt().authorities(permiso("DOC_VER"))))
                .andExpect(status().isForbidden());
        verify(documentoService, never()).subir(any(), any(), any());
    }

    @Test
    void jsonMalFormadoResponde400() throws Exception {
        mvc.perform(post("/api/v1/equipos")
                        .with(jwt().authorities(permiso("EQUIPO_CREAR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ esto no es json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.codigo").value(CodigoError.DATOS_INVALIDOS));
    }
}
