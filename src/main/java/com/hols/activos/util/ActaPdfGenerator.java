package com.hols.activos.util;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;

/**
 * Acta de entrega en PDF (CU-08), con el formato de la pantalla 07 del
 * prototipo: A4 vertical, datos de la entrega, equipo, condiciones, QR y firmas.
 */
@Component
public class ActaPdfGenerator {

    private static final Color AZUL = new Color(0x00, 0x66, 0xCC);
    private static final Color GRIS = new Color(0x55, 0x55, 0x55);
    private static final Color FONDO = new Color(0xF2, 0xF6, 0xFB);
    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final Font EMPRESA = new Font(Font.HELVETICA, 14, Font.BOLD, AZUL);
    private static final Font TITULO = new Font(Font.HELVETICA, 13, Font.BOLD);
    private static final Font NORMAL = new Font(Font.HELVETICA, 10);
    private static final Font NEGRITA = new Font(Font.HELVETICA, 10, Font.BOLD);
    private static final Font PEQUENA = new Font(Font.HELVETICA, 8, Font.NORMAL, GRIS);
    private static final Font CABECERA = new Font(Font.HELVETICA, 9, Font.BOLD, Color.WHITE);

    /** Datos ya resueltos del acta; el generador no consulta nada. */
    public record DatosActa(
            String numero,
            OffsetDateTime fecha,
            Integer idAsignacion,
            String empresaRazonSocial,
            String empresaRuc,
            String empresaEmail,
            String clienteRazonSocial,
            String clienteRuc,
            String colaborador,
            String colaboradorNombre,
            String ubicacion,
            String tecnico,
            String codigoActivo,
            String equipo,
            String serie,
            String especificaciones,
            String observaciones,
            byte[] qrPng,
            DatosDevolucion devolucion) {

        /** Sin datos de devolución es un acta de entrega. */
        public boolean esDevolucion() {
            return devolucion != null;
        }

        // byte[] se compara por contenido, no por referencia (Sonar java:S6218)
        private Object[] campos() {
            return new Object[]{numero, fecha, idAsignacion, empresaRazonSocial, empresaRuc, empresaEmail,
                    clienteRazonSocial, clienteRuc, colaborador, colaboradorNombre, ubicacion, tecnico,
                    codigoActivo, equipo, serie, especificaciones, observaciones, qrPng, devolucion};
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof DatosActa otro && Arrays.deepEquals(campos(), otro.campos());
        }

        @Override
        public int hashCode() {
            return Arrays.deepHashCode(campos());
        }

        @Override
        public String toString() {
            return "DatosActa[" + numero + ", " + codigoActivo + ", QR de " + (qrPng == null ? 0 : qrPng.length) + " bytes]";
        }
    }

    /** Lo que se agrega en el acta de devolución (CU-09). */
    public record DatosDevolucion(OffsetDateTime fecha, String condicion, String observaciones, String recibidoPor) {
    }

    public byte[] generar(DatosActa datos) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document documento = new Document(PageSize.A4, 40, 40, 40, 40);
        String titulo = datos.esDevolucion() ? "ACTA DE DEVOLUCIÓN DE EQUIPO" : "ACTA DE ENTREGA DE EQUIPO";
        try {
            PdfWriter.getInstance(documento, salida);
            documento.addTitle((datos.esDevolucion() ? "Acta de devolución " : "Acta de entrega ") + datos.numero());
            documento.addCreator("Sistema Web de Activos TI");
            documento.open();

            documento.add(encabezado(datos));
            documento.add(separado(new Paragraph(titulo, TITULO), 14, 10));
            documento.add(tablaEntrega(datos));
            documento.add(tablaEquipo(datos));
            documento.add(datos.esDevolucion() ? estadoDevuelto(datos) : condiciones(datos));
            documento.add(bloqueQr(datos));
            documento.add(firmas(datos));
            documento.add(separado(new Paragraph("Documento generado por el Sistema Web de Activos TI · asignación n.º "
                    + datos.idAsignacion(), PEQUENA), 24, 0));
        } catch (DocumentException e) {
            throw new IllegalStateException("No se pudo armar el acta " + datos.numero(), e);
        } finally {
            if (documento.isOpen()) {
                documento.close();
            }
        }
        return salida.toByteArray();
    }

    private PdfPTable encabezado(DatosActa datos) {
        PdfPTable tabla = new PdfPTable(new float[]{3, 1.4f});
        tabla.setWidthPercentage(100);

        PdfPCell empresa = sinBorde();
        empresa.addElement(new Paragraph(datos.empresaRazonSocial(), EMPRESA));
        empresa.addElement(new Paragraph("RUC " + datos.empresaRuc() + " · " + datos.empresaEmail(), PEQUENA));
        tabla.addCell(empresa);

        PdfPCell numero = sinBorde();
        Paragraph codigo = new Paragraph(datos.numero(), NEGRITA);
        codigo.setAlignment(Element.ALIGN_RIGHT);
        OffsetDateTime cuando = datos.esDevolucion() ? datos.devolucion().fecha() : datos.fecha();
        Paragraph fecha = new Paragraph(cuando.atZoneSameInstant(ZONA_LIMA).format(FECHA_HORA), NORMAL);
        fecha.setAlignment(Element.ALIGN_RIGHT);
        numero.addElement(codigo);
        numero.addElement(fecha);
        tabla.addCell(numero);
        return tabla;
    }

    private PdfPTable tablaEntrega(DatosActa datos) {
        PdfPTable tabla = new PdfPTable(new float[]{1.2f, 3.8f});
        tabla.setWidthPercentage(100);
        tabla.setSpacingAfter(12);
        fila(tabla, "Cliente", datos.clienteRazonSocial() + " · RUC " + datos.clienteRuc());
        fila(tabla, datos.esDevolucion() ? "Devuelve" : "Recibe", conGuion(datos.colaborador()));
        fila(tabla, "Ubicación", conGuion(datos.ubicacion()));
        fila(tabla, "Técnico responsable", datos.tecnico());
        if (datos.esDevolucion()) {
            fila(tabla, "Entregado el", datos.fecha().atZoneSameInstant(ZONA_LIMA).format(FECHA_HORA));
        }
        return tabla;
    }

    private Paragraph estadoDevuelto(DatosActa datos) {
        Paragraph bloque = new Paragraph();
        Paragraph estado = new Paragraph();
        estado.add(new Chunk("Estado en que se devuelve: ", NEGRITA));
        estado.add(new Chunk(datos.devolucion().condicion(), NORMAL));
        bloque.add(estado);
        bloque.add(new Paragraph("Con esta acta se cierra la asignación del equipo. El estado indicado queda "
                + "registrado en el historial del equipo.", NORMAL));
        if (datos.devolucion().observaciones() != null) {
            Paragraph obs = new Paragraph();
            obs.add(new Chunk("Observaciones: ", NEGRITA));
            obs.add(new Chunk(datos.devolucion().observaciones(), NORMAL));
            obs.setSpacingBefore(6);
            bloque.add(obs);
        }
        bloque.setSpacingAfter(14);
        return bloque;
    }

    private PdfPTable tablaEquipo(DatosActa datos) {
        PdfPTable tabla = new PdfPTable(new float[]{1, 2.2f, 1.3f, 2.5f});
        tabla.setWidthPercentage(100);
        tabla.setSpacingAfter(14);
        for (String titulo : new String[]{"Código", "Equipo", "Serie", "Especificaciones"}) {
            PdfPCell celda = new PdfPCell(new Phrase(titulo, CABECERA));
            celda.setBackgroundColor(AZUL);
            celda.setPadding(5);
            tabla.addCell(celda);
        }
        for (String valor : new String[]{datos.codigoActivo(), datos.equipo(), conGuion(datos.serie()),
                conGuion(datos.especificaciones())}) {
            PdfPCell celda = new PdfPCell(new Phrase(valor, NORMAL));
            celda.setPadding(5);
            tabla.addCell(celda);
        }
        return tabla;
    }

    private Paragraph condiciones(DatosActa datos) {
        Paragraph bloque = new Paragraph();
        bloque.add(new Paragraph("Condiciones", NEGRITA));
        bloque.add(new Paragraph("El colaborador recibe el equipo en buen estado, con sus accesorios, y se "
                + "compromete a usarlo solo para fines laborales y a devolverlo cuando la empresa lo solicite. "
                + "Cualquier falla debe reportarse a " + conPunto(datos.empresaRazonSocial()), NORMAL));
        if (datos.observaciones() != null) {
            Paragraph obs = new Paragraph();
            obs.add(new Chunk("Observaciones: ", NEGRITA));
            obs.add(new Chunk(datos.observaciones(), NORMAL));
            obs.setSpacingBefore(6);
            bloque.add(obs);
        }
        bloque.setSpacingAfter(14);
        return bloque;
    }

    private PdfPTable bloqueQr(DatosActa datos) {
        PdfPTable tabla = new PdfPTable(new float[]{1, 4});
        tabla.setWidthPercentage(100);
        tabla.setSpacingAfter(36);
        try {
            Image qr = Image.getInstance(datos.qrPng());
            qr.scaleToFit(80, 80);
            PdfPCell celdaQr = sinBorde();
            celdaQr.addElement(qr);
            tabla.addCell(celdaQr);
        } catch (IOException e) {
            throw new UncheckedIOException("QR inválido para el acta " + datos.numero(), e);
        }
        PdfPCell texto = sinBorde();
        texto.setVerticalAlignment(Element.ALIGN_MIDDLE);
        texto.addElement(new Paragraph("Escanea el QR para ver el estado, el historial y los documentos del equipo.",
                PEQUENA));
        tabla.addCell(texto);
        return tabla;
    }

    private PdfPTable firmas(DatosActa datos) {
        PdfPTable tabla = new PdfPTable(2);
        tabla.setWidthPercentage(100);
        if (datos.esDevolucion()) {
            tabla.addCell(firma("Devuelto por", conGuion(datos.colaboradorNombre()), datos.clienteRazonSocial()));
            tabla.addCell(firma("Recibido por", datos.devolucion().recibidoPor(), datos.empresaRazonSocial()));
        } else {
            tabla.addCell(firma("Entregado por", datos.tecnico(), datos.empresaRazonSocial()));
            tabla.addCell(firma("Recibido por", conGuion(datos.colaboradorNombre()), datos.clienteRazonSocial()));
        }
        return tabla;
    }

    private PdfPCell firma(String rol, String nombre, String empresa) {
        PdfPCell celda = sinBorde();
        celda.setPaddingRight(20);
        Paragraph linea = new Paragraph("______________________________", NORMAL);
        celda.addElement(linea);
        celda.addElement(new Paragraph(rol, PEQUENA));
        celda.addElement(new Paragraph(nombre, NEGRITA));
        celda.addElement(new Paragraph(empresa, PEQUENA));
        return celda;
    }

    private static void fila(PdfPTable tabla, String etiqueta, String valor) {
        PdfPCell titulo = new PdfPCell(new Phrase(etiqueta, NEGRITA));
        titulo.setBackgroundColor(FONDO);
        titulo.setPadding(5);
        tabla.addCell(titulo);
        PdfPCell contenido = new PdfPCell(new Phrase(valor, NORMAL));
        contenido.setPadding(5);
        tabla.addCell(contenido);
    }

    private static PdfPCell sinBorde() {
        PdfPCell celda = new PdfPCell();
        celda.setBorder(Rectangle.NO_BORDER);
        return celda;
    }

    private static Paragraph separado(Paragraph parrafo, float antes, float despues) {
        parrafo.setSpacingBefore(antes);
        parrafo.setSpacingAfter(despues);
        return parrafo;
    }

    /** "S.A.C." ya termina en punto: no se agrega otro al cerrar la oración. */
    private static String conPunto(String texto) {
        return texto.endsWith(".") ? texto : texto + ".";
    }

    private static String conGuion(String valor) {
        return valor == null || valor.isBlank() ? "—" : valor;
    }
}
