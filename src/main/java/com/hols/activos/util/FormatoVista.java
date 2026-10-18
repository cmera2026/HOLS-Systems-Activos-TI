package com.hols.activos.util;

import com.hols.activos.constant.EstadoEquipo;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;

/**
 * Formatos que usan las plantillas: ${@fmt.fechaHora(...)}.
 * Las fechas se muestran siempre en hora de Lima, aunque el servidor
 * (Railway) corra en UTC.
 */
@Component("fmt")
public class FormatoVista {

    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");
    private static final Locale ES_PE = Locale.forLanguageTag("es-PE");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public String fecha(LocalDate fecha) {
        return fecha == null ? "—" : fecha.format(FECHA);
    }

    public String fechaHora(OffsetDateTime fecha) {
        return fecha == null ? "—" : fecha.atZoneSameInstant(ZONA_LIMA).format(FECHA_HORA);
    }

    /** "Domingo 18 de octubre de 2026", como el encabezado del panel en el prototipo. */
    public String hoyLargo() {
        LocalDate hoy = LocalDate.now(ZONA_LIMA);
        String dia = hoy.getDayOfWeek().getDisplayName(TextStyle.FULL, ES_PE);
        String mes = hoy.getMonth().getDisplayName(TextStyle.FULL, ES_PE);
        return Character.toUpperCase(dia.charAt(0)) + dia.substring(1)
                + " " + hoy.getDayOfMonth() + " de " + mes + " de " + hoy.getYear();
    }

    public String estado(String codigo) {
        if (codigo == null) {
            return "—";
        }
        return EstadoEquipo.desde(codigo).map(EstadoEquipo::texto).orElse(codigo);
    }

    /** Clase CSS del "pill" de cada estado (ver .pill-* en hols.css). */
    public String claseEstado(String codigo) {
        return codigo == null ? "pill" : "pill pill-" + codigo.toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /** Ancho en % de una barra respecto al valor más alto (gráficos de panel y reportes). */
    public long porcentaje(long valor, long maximo) {
        return maximo <= 0 ? 0 : Math.round(valor * 100.0 / maximo);
    }

    public String movimiento(String tipo) {
        if (tipo == null) {
            return "—";
        }
        return switch (tipo) {
            case "REGISTRO" -> "Registro";
            case "ASIGNACION" -> "Asignación";
            case "DEVOLUCION" -> "Devolución";
            case "CAMBIO_ESTADO" -> "Cambio de estado";
            case "MANTENIMIENTO" -> "Mantenimiento";
            default -> tipo;
        };
    }
}
