package com.hols.activos.util;

import com.google.common.base.Splitter;
import com.google.common.collect.Iterables;
import com.google.common.net.InetAddresses;
import jakarta.servlet.http.HttpServletRequest;

/**
 * IP real del cliente. En Railway la app está detrás de un proxy, así que
 * se toma la primera IP de X-Forwarded-For.
 * <p>
 * Se valida el formato porque va a una columna INET: un valor inventado en la
 * cabecera haría fallar el cast y con él toda la transacción.
 */
public final class IpCliente {

    private static final Splitter POR_COMAS = Splitter.on(',').trimResults().omitEmptyStrings();

    private IpCliente() {
    }

    public static String de(HttpServletRequest request) {
        String reenviada = request.getHeader("X-Forwarded-For");
        if (reenviada != null) {
            return validaONula(Iterables.getFirst(POR_COMAS.split(reenviada), null));
        }
        return validaONula(request.getRemoteAddr());
    }

    static String validaONula(String ip) {
        return ip != null && InetAddresses.isInetAddress(ip) ? ip : null;
    }
}
