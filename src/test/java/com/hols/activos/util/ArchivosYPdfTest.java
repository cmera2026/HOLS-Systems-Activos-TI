package com.hols.activos.util;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.hols.activos.dao.ArchivoDAOLocal;
import com.hols.activos.util.ActaPdfGenerator.DatosActa;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** QR, acta PDF y almacenamiento local, probados con archivos reales. */
class ArchivosYPdfTest {

    private static final String URL_QR = "http://localhost:5500/q/7f3c2a9e-51d0-4b6e-9c1a-2e8d04f6b3a1";

    @TempDir
    Path carpeta;

    @Test
    void elQrGeneradoSeLeeConLaUrlDelEquipo() throws Exception {
        byte[] png = new QrGenerator().png(URL_QR, 300);

        BufferedImage imagen = ImageIO.read(new ByteArrayInputStream(png));
        assertEquals(300, imagen.getWidth());
        String leido = new QRCodeReader().decode(
                new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(imagen)))).getText();
        assertEquals(URL_QR, leido);
    }

    @Test
    void elQrLimitaElTamano() {
        QrGenerator generador = new QrGenerator();
        assertThrows(IllegalArgumentException.class, () -> generador.png(URL_QR, 50));
        assertThrows(IllegalArgumentException.class, () -> generador.png(URL_QR, 5000));
    }

    @Test
    void elActaEsUnPdfConLosDatosDeLaEntrega() throws Exception {
        DatosActa datos = new DatosActa("AE-2026-0007", OffsetDateTime.parse("2026-09-30T10:00:00-05:00"), 7,
                "HOLS SYSTEMS PERÚ S.A.C.", "20600000001", "contacto@hols.test",
                "Distribuidora Norte S.A.C.", "20100000011",
                "Pedro Salazar Vega · DNI/CE 70000002 · Jefe de almacén", "Pedro Salazar Vega",
                "Almacén Callao", "Kevin Huerta", "EQ-000002", "HP ProBook 450 G10 (Laptop)", "HP450-0002",
                "i7-1355U, 16 GB RAM, 1 TB SSD", "Reemplazo de laptop por renovación.",
                new QrGenerator().png(URL_QR, 300), null);

        byte[] pdf = new ActaPdfGenerator().generar(datos);

        assertTrue(new String(pdf, 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF-"));
        PdfReader lector = new PdfReader(pdf);
        String texto = new PdfTextExtractor(lector).getTextFromPage(1);
        lector.close();
        assertTrue(texto.contains("AE-2026-0007"), texto);
        assertTrue(texto.contains("ACTA DE ENTREGA DE EQUIPO"), texto);
        assertTrue(texto.contains("EQ-000002"), texto);
        assertTrue(texto.contains("30/09/2026 10:00"), texto);
        assertTrue(texto.contains("Kevin Huerta"), texto);
    }

    @Test
    void elActaDeDevolucionCambiaTituloYFirmas() throws Exception {
        DatosActa datos = new DatosActa("AD-2026-0007", OffsetDateTime.parse("2026-09-01T09:00:00-05:00"), 7,
                "HOLS SYSTEMS PERÚ S.A.C.", "20600000001", "contacto@hols.test",
                "Distribuidora Norte S.A.C.", "20100000011", "Pedro Salazar Vega", "Pedro Salazar Vega",
                "Almacén Callao", "Kevin Huerta", "EQ-000002", "HP ProBook 450 G10 (Laptop)", "HP450-0002",
                null, null, new QrGenerator().png(URL_QR, 300),
                new ActaPdfGenerator.DatosDevolucion(OffsetDateTime.parse("2026-09-20T17:00:00-05:00"),
                        "En reparación", "Pantalla rota", "Kevin Huerta"));

        PdfReader lector = new PdfReader(new ActaPdfGenerator().generar(datos));
        String texto = new PdfTextExtractor(lector).getTextFromPage(1);
        lector.close();
        assertTrue(texto.contains("ACTA DE DEVOLUCIÓN DE EQUIPO"), texto);
        assertTrue(texto.contains("AD-2026-0007"), texto);
        assertTrue(texto.contains("En reparación"), texto);
        assertTrue(texto.contains("Devuelto por"), texto);
        assertTrue(texto.contains("20/09/2026 17:00"), texto);
    }

    @Test
    void elReportePdfTieneTituloFiltrosYFilas() throws Exception {
        TablaReporte tabla = new TablaReporte("Equipos por cliente", java.util.Map.of("Estado", "ASIGNADO"),
                java.util.List.of("Cliente", "Total"),
                java.util.List.of(java.util.List.of("Yaku Travel S.A.C.", 3L)),
                java.util.List.of("TOTAL", 3L));

        byte[] pdf = new ReportePdfGenerator().generar(tabla);

        PdfReader lector = new PdfReader(pdf);
        String texto = new PdfTextExtractor(lector).getTextFromPage(1);
        lector.close();
        assertTrue(texto.contains("Equipos por cliente"), texto);
        assertTrue(texto.contains("Estado: ASIGNADO"), texto);
        assertTrue(texto.contains("Yaku Travel S.A.C."), texto);
        assertTrue(texto.contains("TOTAL"), texto);
    }

    @Test
    void archivoLocalGuardaLeeYBorra() {
        ArchivoDAOLocal dao = new ArchivoDAOLocal(carpeta.toString());
        byte[] contenido = "%PDF-1.4 hola".getBytes(StandardCharsets.US_ASCII);

        dao.guardar("tenant-1/equipos/5/abc-factura.pdf", contenido);

        assertTrue(Files.exists(carpeta.resolve("tenant-1/equipos/5/abc-factura.pdf")));
        assertArrayEquals(contenido, dao.leer("tenant-1/equipos/5/abc-factura.pdf").orElseThrow());

        dao.eliminar("tenant-1/equipos/5/abc-factura.pdf");
        assertEquals(Optional.empty(), dao.leer("tenant-1/equipos/5/abc-factura.pdf"));
    }

    @Test
    void archivoLocalNoPermiteSalirDeLaCarpeta() {
        ArchivoDAOLocal dao = new ArchivoDAOLocal(carpeta.toString());

        assertThrows(IllegalArgumentException.class, () -> dao.guardar("../fuera.pdf", new byte[]{1}));
        assertThrows(IllegalArgumentException.class, () -> dao.leer("tenant-1/../../fuera.pdf"));
    }

    @Test
    void tipoDeArchivoSeDetectaPorSuContenido() {
        assertEquals(Optional.of(TipoArchivo.PDF), TipoArchivo.detectar("%PDF-1.7".getBytes()));
        assertEquals(Optional.of(TipoArchivo.PNG),
                TipoArchivo.detectar(new QrGenerator().png(URL_QR, 100)));
        assertEquals(Optional.of(TipoArchivo.JPG),
                TipoArchivo.detectar(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0}));
        assertEquals(Optional.empty(), TipoArchivo.detectar("<script>".getBytes()));
    }
}
