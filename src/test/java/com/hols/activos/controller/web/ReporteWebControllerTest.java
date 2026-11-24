package com.hols.activos.controller.web;

import com.hols.activos.config.JwtService;
import com.hols.activos.config.SecurityConfig;
import com.hols.activos.config.UsuarioWeb;
import com.hols.activos.constant.FormatoReporte;
import com.hols.activos.model.dto.ReporteDTO.Disponibilidad;
import com.hols.activos.model.dto.ReporteDTO.DisponibilidadItem;
import com.hols.activos.model.dto.ReporteDTO.PorCliente;
import com.hols.activos.service.CatalogoService;
import com.hols.activos.service.ClienteService;
import com.hols.activos.service.ReporteService;
import com.hols.activos.util.FormatoVista;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(ReporteWebController.class)
@Import({SecurityConfig.class, JwtService.class, FormatoVista.class})
class ReporteWebControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ReporteService reportes;
    @MockitoBean
    private CatalogoService catalogo;
    @MockitoBean
    private ClienteService clientes;

    private static UsuarioWeb usuario(String... permisos) {
        return new UsuarioWeb(3, 1, "gerente@hols.test", "", true, "Ricardo", "Vargas", "GERENTE", "Gerente",
                "HOLS SYSTEMS PERÚ S.A.C.", Set.of(permisos));
    }

    @BeforeEach
    void preparar() {
        when(reportes.disponibilidad()).thenReturn(new Disponibilidad(3,
                List.of(new DisponibilidadItem("DISPONIBLE", 1), new DisponibilidadItem("ASIGNADO", 2))));
        when(reportes.porCliente()).thenReturn(List.of(new PorCliente("Distribuidora Norte S.A.C.", 3, 2, 1, 0, 0)));
    }

    @Test
    void porClienteMuestraLaBarraApilada() throws Exception {
        mvc.perform(get("/reportes").with(user(usuario("REPORTE_VER"))))
                .andExpect(status().isOk())
                .andExpect(view().name("reportes/index"))
                .andExpect(content().string(containsString("Distribuidora Norte S.A.C.")))
                // 2 de 3 equipos asignados: el tramo azul ocupa el 67 %
                .andExpect(content().string(containsString("data-ancho=\"67\"")));
    }

    @Test
    void porTecnicoUsaLosUltimos30DiasSiNoHayRango() throws Exception {
        mvc.perform(get("/reportes").param("vista", "tecnico").with(user(usuario("REPORTE_VER"))))
                .andExpect(status().isOk());
        LocalDate hoy = LocalDate.now(java.time.ZoneId.of("America/Lima"));
        verify(reportes).porTecnico(hoy.minusDays(30), hoy);
    }

    @Test
    void excelSeDescargaComoAdjunto() throws Exception {
        when(reportes.exportarInventario(any(), eq(FormatoReporte.XLSX))).thenReturn(new byte[]{'P', 'K'});

        mvc.perform(get("/reportes/exportar").param("vista", "inventario").with(user(usuario("REPORTE_VER"))))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("attachment")));
    }

    @Test
    void pdfSeAbreEnElNavegador() throws Exception {
        when(reportes.exportarPorCliente(FormatoReporte.PDF)).thenReturn("%PDF-".getBytes());

        mvc.perform(get("/reportes/exportar").param("formato", "pdf").with(user(usuario("REPORTE_VER"))))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", containsString("inline")));
    }

    @Test
    void sinPermisoDeReportes403() throws Exception {
        mvc.perform(get("/reportes").with(user(usuario("EQUIPO_VER"))))
                .andExpect(status().isForbidden());
    }
}
