package com.hols.activos.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

/** Chequeo para Railway: la app responde y la BD acepta conexiones. */
@Service
public class SaludService {

    private static final Logger log = LoggerFactory.getLogger(SaludService.class);
    private static final int TIMEOUT_SEGUNDOS = 3;

    private final DataSource dataSource;

    public SaludService(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public boolean baseDeDatosDisponible() {
        try (Connection conexion = dataSource.getConnection()) {
            return conexion.isValid(TIMEOUT_SEGUNDOS);
        } catch (SQLException e) {
            log.error("La BD no responde: {}", e.getMessage());
            return false;
        }
    }
}
