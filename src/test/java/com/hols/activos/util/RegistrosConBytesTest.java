package com.hols.activos.util;

import com.hols.activos.model.dto.DocumentoDTO.ArchivoDescarga;
import com.hols.activos.model.dto.DocumentoDTO.ArchivoEntrante;
import com.hols.activos.service.ActaService.ActaPdf;
import com.hols.activos.util.ActaPdfGenerator.DatosActa;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Sonar java:S6218: los records con byte[] se comparan por el contenido del arreglo. */
class RegistrosConBytesTest {

    private static final OffsetDateTime FECHA = OffsetDateTime.parse("2026-11-18T10:00:00-05:00");

    @Test
    @DisplayName("Dos actas con el mismo PDF son iguales aunque sean arreglos distintos")
    void actaPdfComparaPorContenido() {
        ActaPdf a = new ActaPdf("ACT-1", new byte[]{1, 2, 3});
        ActaPdf b = new ActaPdf("ACT-1", new byte[]{1, 2, 3});

        assertThat(a).isEqualTo(b).hasSameHashCodeAs(b).isNotEqualTo(new ActaPdf("ACT-1", new byte[]{9}));
        assertThat(a.equals(new Object())).isFalse();
        assertThat(a.toString()).isEqualTo("ActaPdf[ACT-1, 3 bytes]");
        assertThat(new ActaPdf("ACT-2", null).toString()).contains("0 bytes");
    }

    @Test
    @DisplayName("Archivos subidos y descargados: iguales por contenido; toString no imprime los bytes")
    void archivosComparanPorContenido() {
        ArchivoEntrante e1 = new ArchivoEntrante("factura.pdf", new byte[]{7, 7});
        ArchivoEntrante e2 = new ArchivoEntrante("factura.pdf", new byte[]{7, 7});
        assertThat(e1).isEqualTo(e2).hasSameHashCodeAs(e2).isNotEqualTo(new ArchivoEntrante("otra.pdf", new byte[]{7, 7}));
        assertThat(e1).hasToString("ArchivoEntrante[factura.pdf, 2 bytes]");
        assertThat(new ArchivoEntrante("vacio.pdf", null).toString()).contains("0 bytes");

        ArchivoDescarga d1 = new ArchivoDescarga("acta.pdf", "application/pdf", new byte[]{5});
        ArchivoDescarga d2 = new ArchivoDescarga("acta.pdf", "application/pdf", new byte[]{5});
        assertThat(d1).isEqualTo(d2).hasSameHashCodeAs(d2)
                .isNotEqualTo(new ArchivoDescarga("acta.pdf", "application/pdf", new byte[]{6}));
        assertThat(d1).hasToString("ArchivoDescarga[acta.pdf, application/pdf, 1 bytes]");
        assertThat(new ArchivoDescarga("x", "text/plain", null).toString()).contains("0 bytes");
    }

    @Test
    @DisplayName("Datos del acta: el QR se compara por contenido")
    void datosActaComparaElQrPorContenido() {
        DatosActa a = datos(new byte[]{4, 2});
        DatosActa b = datos(new byte[]{4, 2});

        assertThat(a).isEqualTo(b).hasSameHashCodeAs(b).isNotEqualTo(datos(new byte[]{0}));
        assertThat(a).isNotEqualTo(null);
        assertThat(a).hasToString("DatosActa[ACT-9, HOLS-0001, QR de 2 bytes]");
        assertThat(datos(null).toString()).contains("QR de 0 bytes");
        assertThat(a.esDevolucion()).isFalse();
    }

    private static DatosActa datos(byte[] qr) {
        return new DatosActa("ACT-9", FECHA, 1, "HOLS", "20123456789", "soporte@hols.test", "Cliente SAC",
                "20987654321", "Ana", "Ana Pérez", "Lima", "Técnico 1", "HOLS-0001", "Laptop", "SN-1",
                "16 GB", "Sin observaciones", qr, null);
    }
}
