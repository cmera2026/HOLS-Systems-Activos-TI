package com.hols.activos.util;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * Reportes en PDF (docs/REPORTES.md, Exportación): encabezado con el título, la
 * fecha de generación y los filtros usados, y la tabla en A4 horizontal.
 * Recibe la misma {@link TablaReporte} que el Excel, así los dos formatos muestran lo mismo.
 */
@Component
public class ReportePdfGenerator {

    private static final Color AZUL = new Color(0x0F, 0x5E, 0x6E);
    private static final Color GRIS = new Color(0x55, 0x55, 0x55);
    private static final Color FONDO_TOTAL = new Color(0xE4, 0xEC, 0xEE);
    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final Font TITULO = new Font(Font.HELVETICA, 14, Font.BOLD, AZUL);
    private static final Font SUAVE = new Font(Font.HELVETICA, 8, Font.NORMAL, GRIS);
    private static final Font CABECERA = new Font(Font.HELVETICA, 8, Font.BOLD, Color.WHITE);
    private static final Font CELDA = new Font(Font.HELVETICA, 8);
    private static final Font TOTAL = new Font(Font.HELVETICA, 8, Font.BOLD);

    public byte[] generar(TablaReporte tabla) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document documento = new Document(PageSize.A4.rotate(), 28, 28, 28, 28);
        try {
            PdfWriter.getInstance(documento, salida);
            documento.addTitle(tabla.titulo());
            documento.addCreator("Sistema Web de Activos TI");
            documento.open();

            documento.add(new Paragraph(tabla.titulo(), TITULO));
            documento.add(new Paragraph("Generado: " + LocalDateTime.now(ZONA_LIMA).format(FECHA_HORA), SUAVE));
            for (Map.Entry<String, String> filtro : tabla.filtros().entrySet()) {
                documento.add(new Paragraph(filtro.getKey() + ": " + filtro.getValue(), SUAVE));
            }
            documento.add(new Paragraph(" ", SUAVE));
            documento.add(cuerpo(tabla));
        } catch (DocumentException e) {
            throw new IllegalStateException("No se pudo generar el PDF " + tabla.titulo(), e);
        } finally {
            if (documento.isOpen()) {
                documento.close();
            }
        }
        return salida.toByteArray();
    }

    private PdfPTable cuerpo(TablaReporte datos) {
        PdfPTable tabla = new PdfPTable(datos.columnas().size());
        tabla.setWidthPercentage(100);
        tabla.setHeaderRows(1);   // el encabezado se repite en cada página
        for (String columna : datos.columnas()) {
            PdfPCell celda = new PdfPCell(new Phrase(columna, CABECERA));
            celda.setBackgroundColor(AZUL);
            celda.setPadding(4);
            tabla.addCell(celda);
        }
        for (List<Object> fila : datos.filas()) {
            agregarFila(tabla, fila, datos.columnas().size(), CELDA, null);
        }
        if (!datos.totales().isEmpty()) {
            agregarFila(tabla, datos.totales(), datos.columnas().size(), TOTAL, FONDO_TOTAL);
        }
        return tabla;
    }

    private static void agregarFila(PdfPTable tabla, List<?> valores, int columnas, Font fuente, Color fondo) {
        for (int i = 0; i < columnas; i++) {
            Object valor = i < valores.size() ? valores.get(i) : null;
            PdfPCell celda = new PdfPCell(new Phrase(texto(valor), fuente));
            celda.setPadding(4);
            if (valor instanceof Number) {
                celda.setHorizontalAlignment(Element.ALIGN_RIGHT);
            }
            if (fondo != null) {
                celda.setBackgroundColor(fondo);
            }
            tabla.addCell(celda);
        }
    }

    static String texto(Object valor) {
        return switch (valor) {
            case null -> "";
            case BigDecimal decimal -> "%,.2f".formatted(decimal);
            case Boolean b -> b ? "Sí" : "No";
            case LocalDate fecha -> fecha.format(FECHA);
            case OffsetDateTime fechaHora -> fechaHora.atZoneSameInstant(ZONA_LIMA).format(FECHA_HORA);
            default -> valor.toString();
        };
    }
}
