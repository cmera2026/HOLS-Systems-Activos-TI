package com.hols.activos.service;

import com.hols.activos.dao.EquipoDAO;
import com.hols.activos.exception.RecursoNoEncontradoException;
import com.hols.activos.model.Equipo;
import com.hols.activos.util.QrGenerator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Etiqueta QR de cada equipo. El QR lleva QR_BASE_URL + codigo_qr (un UUID),
 * nunca el id: así nadie puede cambiar un número y ver otro equipo.
 */
@Service
@Transactional(readOnly = true)
public class QrService {

    public static final int TAMANO_ETIQUETA = 300;

    private final EquipoDAO equipoDAO;
    private final QrGenerator generador;
    private final ContextoOperacion contexto;
    private final String urlBase;

    public QrService(EquipoDAO equipoDAO, QrGenerator generador, ContextoOperacion contexto,
                     @Value("${app.qr.base-url}") String urlBase) {
        this.equipoDAO = equipoDAO;
        this.generador = generador;
        this.contexto = contexto;
        this.urlBase = urlBase;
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
        return urlBase + codigoQr;
    }
}
