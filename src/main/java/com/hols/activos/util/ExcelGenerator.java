package com.hols.activos.util;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * Arma reportes .xlsx con el estilo del sistema (encabezado azul #0066CC).
 * <p>
 * El ancho de columna se calcula por la longitud del texto: autoSizeColumn
 * necesita fuentes instaladas y en el contenedor de Railway no las hay.
 */
@Component
public class ExcelGenerator {

    public static final String TIPO_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private static final byte[] AZUL_HOLS = {0x00, 0x66, (byte) 0xCC};
    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final int ANCHO_MAXIMO = 60;

    public byte[] generar(TablaReporte hoja) {
        try (XSSFWorkbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            Estilos estilos = new Estilos(libro);
            Sheet sheet = libro.createSheet(nombreDeHoja(hoja.titulo()));

            int fila = escribirCabecera(sheet, hoja, estilos);
            int filaEncabezados = fila;
            fila = escribirFila(sheet, fila, List.copyOf(hoja.columnas()), estilos.encabezado, estilos);
            for (List<Object> datos : hoja.filas()) {
                fila = escribirFila(sheet, fila, datos, estilos.normal, estilos);
            }
            if (!hoja.totales().isEmpty()) {
                escribirFila(sheet, fila, hoja.totales(), estilos.total, estilos);
            }

            sheet.createFreezePane(0, filaEncabezados + 1);
            if (!hoja.filas().isEmpty()) {
                sheet.setAutoFilter(new CellRangeAddress(filaEncabezados, filaEncabezados + hoja.filas().size(),
                        0, hoja.columnas().size() - 1));
            }
            ajustarAnchos(sheet, hoja);

            libro.write(salida);
            return salida.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo generar el Excel " + hoja.titulo(), e);
        }
    }

    /** Título, fecha de generación y los filtros usados en las primeras filas. */
    private int escribirCabecera(Sheet sheet, TablaReporte hoja, Estilos estilos) {
        int fila = 0;
        Cell titulo = sheet.createRow(fila++).createCell(0);
        titulo.setCellValue(hoja.titulo());
        titulo.setCellStyle(estilos.titulo);

        sheet.createRow(fila++).createCell(0)
                .setCellValue("Generado: " + LocalDateTime.now(ZONA_LIMA).format(FECHA_HORA));

        for (Map.Entry<String, String> filtro : hoja.filtros().entrySet()) {
            Row row = sheet.createRow(fila++);
            row.createCell(0).setCellValue(filtro.getKey() + ":");
            row.createCell(1).setCellValue(filtro.getValue());
        }
        return fila + 1;
    }

    private int escribirFila(Sheet sheet, int numero, List<?> valores, CellStyle estiloTexto, Estilos estilos) {
        Row row = sheet.createRow(numero);
        for (int col = 0; col < valores.size(); col++) {
            escribirCelda(row.createCell(col), valores.get(col), estiloTexto, estilos);
        }
        return numero + 1;
    }

    private void escribirCelda(Cell celda, Object valor, CellStyle estiloTexto, Estilos estilos) {
        celda.setCellStyle(estiloTexto);
        switch (valor) {
            case null -> celda.setBlank();
            case BigDecimal decimal -> {
                celda.setCellValue(decimal.doubleValue());
                celda.setCellStyle(estiloTexto == estilos.total ? estilos.total : estilos.decimal);
            }
            case Number numero -> celda.setCellValue(numero.doubleValue());
            case Boolean b -> celda.setCellValue(b ? "Sí" : "No");
            case LocalDate fecha -> {
                celda.setCellValue(fecha);
                celda.setCellStyle(estilos.fecha);
            }
            case OffsetDateTime fechaHora ->
                    celda.setCellValue(fechaHora.atZoneSameInstant(ZONA_LIMA).format(FECHA_HORA));
            default -> celda.setCellValue(valor.toString());
        }
    }

    private void ajustarAnchos(Sheet sheet, TablaReporte hoja) {
        for (int col = 0; col < hoja.columnas().size(); col++) {
            int maximo = hoja.columnas().get(col).length();
            for (List<Object> datos : hoja.filas()) {
                if (col < datos.size() && datos.get(col) != null) {
                    maximo = Math.max(maximo, datos.get(col).toString().length());
                }
            }
            sheet.setColumnWidth(col, Math.min(maximo + 3, ANCHO_MAXIMO) * 256);
        }
    }

    /** Excel no admite ciertos caracteres en el nombre de hoja y corta a 31. */
    private static String nombreDeHoja(String titulo) {
        String limpio = titulo.replaceAll("[\\\\/?*\\[\\]:]", " ").trim();
        return limpio.length() > 31 ? limpio.substring(0, 31) : limpio;
    }

    private static final class Estilos {
        final CellStyle titulo;
        final CellStyle encabezado;
        final CellStyle normal;
        final CellStyle decimal;
        final CellStyle fecha;
        final CellStyle total;

        Estilos(XSSFWorkbook libro) {
            Font negrita = libro.createFont();
            negrita.setBold(true);

            Font tituloFont = libro.createFont();
            tituloFont.setBold(true);
            tituloFont.setFontHeightInPoints((short) 14);
            titulo = libro.createCellStyle();
            titulo.setFont(tituloFont);

            Font blanca = libro.createFont();
            blanca.setBold(true);
            blanca.setColor(IndexedColors.WHITE.getIndex());
            XSSFCellStyle cabecera = libro.createCellStyle();
            cabecera.setFont(blanca);
            cabecera.setFillForegroundColor(new XSSFColor(AZUL_HOLS, null));
            cabecera.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            conBordes(cabecera);
            encabezado = cabecera;

            normal = libro.createCellStyle();
            conBordes(normal);

            decimal = libro.createCellStyle();
            decimal.cloneStyleFrom(normal);
            decimal.setDataFormat(libro.createDataFormat().getFormat("#,##0.00"));

            fecha = libro.createCellStyle();
            fecha.cloneStyleFrom(normal);
            fecha.setDataFormat(libro.createDataFormat().getFormat("dd/mm/yyyy"));

            total = libro.createCellStyle();
            total.cloneStyleFrom(normal);
            total.setFont(negrita);
        }

        private static void conBordes(CellStyle estilo) {
            estilo.setBorderTop(BorderStyle.THIN);
            estilo.setBorderBottom(BorderStyle.THIN);
            estilo.setBorderLeft(BorderStyle.THIN);
            estilo.setBorderRight(BorderStyle.THIN);
        }
    }
}
