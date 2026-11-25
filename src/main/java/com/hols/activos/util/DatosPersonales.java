package com.hols.activos.util;

import org.apache.commons.lang3.StringUtils;

/**
 * Datos personales que pasan por los logs (Ley N.° 29733): se muestra lo justo
 * para reconocer el caso, nunca el dato completo.
 */
public final class DatosPersonales {

    private static final String OCULTO = "***";

    private DatosPersonales() {
    }

    /** coordinador@hols.test → c***@hols.test. Si no parece un correo, solo ***. */
    public static String correo(String email) {
        String limpio = StringUtils.trimToEmpty(email);
        int arroba = limpio.indexOf('@');
        if (arroba <= 0 || arroba != limpio.lastIndexOf('@') || arroba == limpio.length() - 1) {
            return OCULTO;
        }
        return limpio.charAt(0) + OCULTO + limpio.substring(arroba);
    }
}
