package com.hols.activos.service;

import com.hols.activos.Datos;
import com.hols.activos.constant.CodigoError;
import com.hols.activos.constant.EstadoEquipo;
import com.hols.activos.dao.ArchivoDAO;
import com.hols.activos.dao.AsignacionDAO;
import com.hols.activos.dao.DocumentoDAO;
import com.hols.activos.dao.EquipoDAO;
import com.hols.activos.dao.TipoDocumentoDAO;
import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.exception.ReglaNegocioException;
import com.hols.activos.model.Asignacion;
import com.hols.activos.model.Documento;
import com.hols.activos.model.TipoDocumento;
import com.hols.activos.model.dto.DocumentoDTO.ArchivoDescarga;
import com.hols.activos.model.dto.DocumentoDTO.ArchivoEntrante;
import com.hols.activos.model.dto.DocumentoDTO.Subida;
import com.hols.activos.model.dto.EquipoDTO.DocumentoItem;
import com.hols.activos.util.TipoArchivo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocumentoServiceTest {

    private static final byte[] PDF = "%PDF-1.7\n contenido de prueba".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] EJECUTABLE = {'M', 'Z', 0x00, 0x01};

    @Mock
    private DocumentoDAO documentoDAO;
    @Mock
    private EquipoDAO equipoDAO;
    @Mock
    private AsignacionDAO asignacionDAO;
    @Mock
    private TipoDocumentoDAO tipoDocumentoDAO;
    @Mock
    private ArchivoDAO archivoDAO;
    @Mock
    private ContextoOperacion contexto;

    private DocumentoService service;

    @BeforeEach
    void preparar() {
        service = new DocumentoService(documentoDAO, equipoDAO, asignacionDAO, tipoDocumentoDAO, archivoDAO, contexto);
        lenient().when(contexto.paraEscritura()).thenReturn(Datos.coordinador());
        lenient().when(contexto.empresa()).thenReturn(Datos.EMPRESA);
    }

    private static TipoDocumento factura() {
        TipoDocumento tipo = new TipoDocumento();
        tipo.setIdTipoDocumento((short) 3);
        tipo.setCodigo("FACTURA");
        tipo.setNombre("Factura");
        return tipo;
    }

    private void equipoYTipoExisten() {
        when(equipoDAO.findByIdEquipoAndIdEmpresaSoporte(5, Datos.EMPRESA))
                .thenReturn(Optional.of(Datos.equipo(5, EstadoEquipo.DISPONIBLE)));
        when(tipoDocumentoDAO.findById((short) 3)).thenReturn(Optional.of(factura()));
    }

    @Test
    void guardaArchivoYFilaConRutaPorTenantYTipoReal() {
        equipoYTipoExisten();
        when(documentoDAO.saveAndFlush(any(Documento.class))).thenAnswer(inv -> inv.getArgument(0));

        // El navegador dice .jpg pero el contenido es PDF: manda el contenido
        DocumentoItem item = service.subir(5, new Subida((short) 3, null, " Factura F001-1234 "),
                new ArchivoEntrante("C:\\fakepath\\Factura Dell ñ.jpg", PDF));

        ArgumentCaptor<String> ruta = ArgumentCaptor.forClass(String.class);
        verify(archivoDAO).guardar(ruta.capture(), eq(PDF));
        assertTrue(ruta.getValue().startsWith("tenant-1/equipos/5/"), ruta.getValue());
        assertTrue(ruta.getValue().endsWith("-Factura_Dell_n.pdf"), ruta.getValue());

        assertEquals("Factura_Dell_n.pdf", item.nombreArchivo());
        assertEquals("application/pdf", item.tipoMime());
        assertEquals(PDF.length, item.tamanoBytes());
        assertEquals("Factura F001-1234", item.descripcion());
    }

    @Test
    void rechazaArchivosQueNoSonPdfJpgNiPng() {
        ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> service.subir(5,
                new Subida((short) 3, null, null), new ArchivoEntrante("factura.pdf", EJECUTABLE)));

        assertEquals(CodigoError.DATOS_INVALIDOS, error.getCodigo());
        verify(archivoDAO, never()).guardar(anyString(), any());
    }

    @Test
    void rechazaArchivosVaciosOMayoresA10Mb() {
        byte[] grande = new byte[TipoArchivo.TAMANO_MAXIMO + 1];
        System.arraycopy(PDF, 0, grande, 0, PDF.length);

        assertThrows(ReglaNegocioException.class, () -> service.subir(5, new Subida((short) 3, null, null),
                new ArchivoEntrante("vacio.pdf", new byte[0])));
        assertThrows(ReglaNegocioException.class, () -> service.subir(5, new Subida((short) 3, null, null),
                new ArchivoEntrante("grande.pdf", grande)));
        verify(archivoDAO, never()).guardar(anyString(), any());
    }

    @Test
    void siLaBdRechazaLaFilaSeBorraElArchivo() {
        equipoYTipoExisten();
        when(documentoDAO.saveAndFlush(any(Documento.class)))
                .thenThrow(new DataIntegrityViolationException("ruta duplicada"));

        assertThrows(DataIntegrityViolationException.class, () -> service.subir(5,
                new Subida((short) 3, null, null), new ArchivoEntrante("f.pdf", PDF)));

        ArgumentCaptor<String> ruta = ArgumentCaptor.forClass(String.class);
        verify(archivoDAO).guardar(ruta.capture(), eq(PDF));
        verify(archivoDAO).eliminar(ruta.getValue());
    }

    @Test
    void laAsignacionDebeSerDelMismoEquipo() {
        equipoYTipoExisten();
        Asignacion deOtroEquipo = new Asignacion();
        deOtroEquipo.setEquipo(Datos.equipo(9, EstadoEquipo.ASIGNADO));
        when(asignacionDAO.findById(7)).thenReturn(Optional.of(deOtroEquipo));

        assertThrows(ReglaNegocioException.class, () -> service.subir(5,
                new Subida((short) 3, 7, null), new ArchivoEntrante("acta.pdf", PDF)));
        verify(archivoDAO, never()).guardar(anyString(), any());
    }

    @Test
    void noSeSubenDocumentosAEquiposDeOtraEmpresa() {
        when(equipoDAO.findByIdEquipoAndIdEmpresaSoporte(5, Datos.EMPRESA)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> service.subir(5,
                new Subida((short) 3, null, null), new ArchivoEntrante("f.pdf", PDF)));
    }

    @Test
    void descargaElArchivoDeUnDocumentoPropio() {
        Documento documento = new Documento();
        documento.setNombreArchivo("factura.pdf");
        documento.setTipoMime("application/pdf");
        documento.setRutaArchivo("tenant-1/equipos/5/abc-factura.pdf");
        when(documentoDAO.findByIdDocumentoAndEquipoIdEmpresaSoporte(2, Datos.EMPRESA))
                .thenReturn(Optional.of(documento));
        when(archivoDAO.leer("tenant-1/equipos/5/abc-factura.pdf")).thenReturn(Optional.of(PDF));

        ArchivoDescarga descarga = service.descargar(2);

        assertEquals("factura.pdf", descarga.nombre());
        assertArrayEquals(PDF, descarga.contenido());
    }

    @Test
    void documentoDeOtraEmpresaNoExiste() {
        when(documentoDAO.findByIdDocumentoAndEquipoIdEmpresaSoporte(2, Datos.EMPRESA)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> service.descargar(2));
        verify(archivoDAO, never()).leer(anyString());
    }

    @Test
    void elNombreDelArchivoSeLimpia() {
        assertEquals("passwd.png", DocumentoService.nombreSeguro("../../etc/passwd", TipoArchivo.PNG));
        assertEquals("documento.pdf", DocumentoService.nombreSeguro(null, TipoArchivo.PDF));
        assertEquals("documento.jpg", DocumentoService.nombreSeguro("...", TipoArchivo.JPG));
        assertEquals("Garantia_3_anos.pdf", DocumentoService.nombreSeguro("Garantía 3 años.PDF", TipoArchivo.PDF));
    }
}
