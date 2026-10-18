package com.hols.activos.util;

import com.google.common.base.Preconditions;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Imagen PNG del código QR (CU-04). Se usa corrección de errores media para
 * que la etiqueta se siga leyendo aunque esté algo gastada o rayada.
 */
@Component
public class QrGenerator {

    public static final int TAMANO_MINIMO = 100;
    public static final int TAMANO_MAXIMO = 1000;

    private static final Map<EncodeHintType, Object> OPCIONES = Map.of(
            EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M,
            EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name(),
            EncodeHintType.MARGIN, 1);

    public byte[] png(String contenido, int tamano) {
        Preconditions.checkArgument(contenido != null && !contenido.isBlank(), "El QR necesita contenido");
        Preconditions.checkArgument(tamano >= TAMANO_MINIMO && tamano <= TAMANO_MAXIMO,
                "El tamaño del QR debe estar entre %s y %s px", TAMANO_MINIMO, TAMANO_MAXIMO);
        try {
            BitMatrix matriz = new QRCodeWriter().encode(contenido, BarcodeFormat.QR_CODE, tamano, tamano, OPCIONES);
            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matriz, "PNG", salida);
            return salida.toByteArray();
        } catch (WriterException e) {
            throw new IllegalStateException("No se pudo generar el QR", e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
