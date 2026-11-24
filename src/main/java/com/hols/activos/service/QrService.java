package com.hols.activos.service;

import com.hols.activos.dao.EquipoDAO;
import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.model.Equipo;
import com.hols.activos.util.QrGenerator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.UUID;

/**
 * Etiqueta QR de cada equipo. El QR lleva QR_BASE_URL + codigo_qr (un UUID),
 * nunca el id: así nadie puede cambiar un número y ver otro equipo.
 * <p>
 * Si QR_BASE_URL está vacío (pruebas en la red local, donde la IP la da el DHCP
 * y cambia), el QR usa la misma dirección con la que se abrió el sistema: si el
 * celular entró por http://192.168.18.44:8080, el QR apunta ahí. En producción
 * QR_BASE_URL se fija con la URL de Railway, porque las etiquetas impresas no
 * pueden depender de la dirección de quien las imprimió.
 */
@Service
@Transactional(readOnly = true)
public class QrService {

    public static final int TAMANO_ETIQUETA = 300;
    static final String RUTA_QR = "/q/";
    // Sin petición web (tareas en segundo plano) y sin QR_BASE_URL
    static final String URL_POR_DEFECTO = "http://localhost:8080" + RUTA_QR;

    private final EquipoDAO equipoDAO;
    private final QrGenerator generador;
    private final ContextoOperacion contexto;
    private final String urlBase;

    public QrService(EquipoDAO equipoDAO, QrGenerator generador, ContextoOperacion contexto,
                     @Value("${app.qr.base-url}") String urlBase) {
        this.equipoDAO = equipoDAO;
        this.generador = generador;
        this.contexto = contexto;
        this.urlBase = urlBase == null ? "" : urlBase.trim();
    }

    public byte[] etiqueta(Integer idEquipo, int tamano) {
        Equipo equipo = equipoDAO.findByIdEquipoAndIdEmpresaSoporte(idEquipo, contexto.empresa())
                .orElseThrow(() -> new RecursoNoEncontradoException("Equipo", idEquipo));
        return imagen(equipo.getCodigoQr(), tamano);
    }

    /** También lo usa el acta de entrega, que ya tiene el equipo cargado. */
    public byte[] imagen(UUID codigoQr, int tamano) {
        return generador.png(urlDe(codigoQr), tamano);
    }

    public String urlDe(UUID codigoQr) {
        return base() + codigoQr;
    }

    private String base() {
        if (!urlBase.isEmpty()) {
            return urlBase;
        }
        if (RequestContextHolder.getRequestAttributes() == null) {
            return URL_POR_DEFECTO;
        }
        return ServletUriComponentsBuilder.fromCurrentContextPath().path(RUTA_QR).toUriString();
    }
}
