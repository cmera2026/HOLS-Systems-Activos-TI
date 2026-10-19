package com.hols.activos.config;

import com.google.common.base.Stopwatch;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Una línea de log por petición: método, ruta, status y tiempo. Sirve para
 * vigilar los tiempos objetivo (búsqueda &lt; 3 s, reportes &lt; 10 s).
 * No se registran query strings ni cuerpos para no dejar datos sensibles en el log.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RegistroPeticionesFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RegistroPeticionesFilter.class);
    private static final long LENTA_MS = 3000;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Stopwatch reloj = Stopwatch.createStarted();
        MDC.put("peticion", UUID.randomUUID().toString().substring(0, 8));
        try {
            chain.doFilter(request, response);
        } finally {
            long ms = reloj.elapsed(TimeUnit.MILLISECONDS);
            if (ms > LENTA_MS) {
                log.warn("{} {} -> {} en {} ms (lenta)", request.getMethod(), request.getRequestURI(),
                        response.getStatus(), ms);
            } else {
                log.info("{} {} -> {} en {} ms", request.getMethod(), request.getRequestURI(),
                        response.getStatus(), ms);
            }
            MDC.remove("peticion");
        }
    }

    /** Se registran las páginas y la API; los archivos estáticos solo harían ruido. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String ruta = request.getRequestURI();
        return ruta.startsWith("/css/") || ruta.startsWith("/js/") || ruta.startsWith("/img/")
                || ruta.equals("/favicon.svg");
    }
}
