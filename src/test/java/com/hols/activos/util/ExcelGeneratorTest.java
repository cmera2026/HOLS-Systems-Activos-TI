package com.hols.activos.util;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExcelGeneratorTest {

    private final ExcelGenerator generator = new ExcelGenerator();

    private static XSSFWorkbook abrir(byte[] archivo) throws IOException {
        return new XSSFWorkbook(new ByteArrayInputStream(archivo));
    }

    private static int filaConTexto(Sheet hoja, String texto) {
        for (Row fila : hoja) {
            if (fila.getCell(0) != null && texto.equals(fila.getCell(0).toString())) {
                return fila.getRowNum();
            }
        }
        return -1;
    }

    @Test
    void escribeTituloFiltrosEncabezadosDatosYTotales() throws IOException {
        Map<String, String> filtros = new LinkedHashMap<>();
        filtros.put("Estado", "DISPONIBLE");
        TablaReporte hoja = new TablaReporte("Inventario general", filtros,
                List.of("Código", "Costo", "Garantía vigente"),
                List.of(List.of("EQ-000001", new BigDecimal("3899.90"), true),
                        Arrays.asList("EQ-000002", null, false)),
                List.of("Total: 2"));

        try (XSSFWorkbook libro = abrir(generator.generar(hoja))) {
            Sheet sheet = libro.getSheetAt(0);
            assertEquals("Inventario general", sheet.getSheetName());
            assertEquals("Inventario general", sheet.getRow(0).getCell(0).getStringCellValue());
            assertTrue(sheet.getRow(1).getCell(0).getStringCellValue().startsWith("Generado:"));
            assertEquals("DISPONIBLE", sheet.getRow(2).getCell(1).getStringCellValue());

            int encabezado = filaConTexto(sheet, "Código");
            assertTrue(encabezado > 2);
            Row primera = sheet.getRow(encabezado + 1);
            assertEquals("EQ-000001", primera.getCell(0).getStringCellValue());
            assertEquals(3899.90, primera.getCell(1).getNumericCellValue(), 0.001);
            assertEquals("Sí", primera.getCell(2).getStringCellValue());
            assertEquals("No", sheet.getRow(encabezado + 2).getCell(2).getStringCellValue());
            assertEquals("Total: 2", sheet.getRow(encabezado + 3).getCell(0).getStringCellValue());
        }
    }

    @Test
    void generaUnArchivoValidoAunSinFilas() throws IOException {
        TablaReporte vacia = new TablaReporte("Equipos por cliente", Map.of(), List.of("Cliente", "Total"), List.of(), null);

        try (XSSFWorkbook libro = abrir(generator.generar(vacia))) {
            assertEquals(1, libro.getNumberOfSheets());
        }
    }

    @Test
    void limpiaCaracteresQueExcelNoAceptaEnElNombreDeHoja() throws IOException {
        TablaReporte hoja = new TablaReporte("Reporte 2026/09: equipos [prueba] con un nombre muy largo",
                Map.of(), List.of("A"), List.of(), null);

        try (XSSFWorkbook libro = abrir(generator.generar(hoja))) {
            String nombre = libro.getSheetAt(0).getSheetName();
            assertTrue(nombre.length() <= 31);
            assertTrue(nombre.chars().noneMatch(c -> "/:[]".indexOf(c) >= 0));
        }
    }

    @Test
    void exigeTituloYColumnas() {
        assertThrows(IllegalArgumentException.class, () -> new TablaReporte(" ", null, List.of("A"), null, null));
        assertThrows(IllegalArgumentException.class, () -> new TablaReporte("X", null, List.of(), null, null));
    }
}
