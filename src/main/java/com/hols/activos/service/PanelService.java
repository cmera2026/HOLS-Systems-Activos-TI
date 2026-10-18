package com.hols.activos.service;

import com.hols.activos.constant.EstadoEquipo;
import com.hols.activos.dao.InventarioEquipoDAO;
import com.hols.activos.dao.MovimientoDAO;
import com.hols.activos.model.dto.PanelDTO;
import com.hols.activos.model.dto.PanelDTO.GarantiaVencida;
import com.hols.activos.model.dto.PanelDTO.Movimiento;
import com.hols.activos.model.dto.ReporteDTO.PorCliente;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Arma el panel principal reutilizando los reportes ya existentes. */
@Service
@Transactional(readOnly = true)
public class PanelService {

    private static final int MOVIMIENTOS_RECIENTES = 6;

    private final ReporteService reportes;
    private final MovimientoDAO movimientoDAO;
    private final InventarioEquipoDAO inventarioDAO;
    private final ContextoOperacion contexto;

    public PanelService(ReporteService reportes, MovimientoDAO movimientoDAO, InventarioEquipoDAO inventarioDAO,
                        ContextoOperacion contexto) {
        this.reportes = reportes;
        this.movimientoDAO = movimientoDAO;
        this.inventarioDAO = inventarioDAO;
        this.contexto = contexto;
    }

    public PanelDTO panel() {
        Integer empresa = contexto.empresa();
        List<PorCliente> porCliente = reportes.porCliente();
        long maximo = porCliente.stream().mapToLong(PorCliente::total).max().orElse(0);

        List<Movimiento> recientes = movimientoDAO.recientes(empresa, Limit.of(MOVIMIENTOS_RECIENTES)).stream()
                .map(Movimiento::desde)
                .toList();
        List<GarantiaVencida> vencidas = inventarioDAO
                .findTop5ByIdEmpresaSoporteAndGarantiaVigenteFalseAndEstadoNotOrderByFechaFinGarantiaDesc(
                        empresa, EstadoEquipo.DESCARTADO.name())
                .stream()
                .map(GarantiaVencida::desde)
                .toList();

        return new PanelDTO(reportes.disponibilidad(), porCliente, maximo, recientes, vencidas);
    }
}
