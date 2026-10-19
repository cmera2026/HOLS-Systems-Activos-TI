package com.hols.activos.controller.api;

import com.hols.activos.config.JwtService;
import com.hols.activos.config.SecurityConfig;
import com.hols.activos.constant.FormatoReporte;
import com.hols.activos.model.dto.ReporteDTO.Facturacion;
import com.hols.activos.service.ReporteService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ReporteController.class)
@Import({SecurityConfig.class, JwtService.class})
class ReporteControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ReporteService service;

    @Test
    void facturacionSoloParaElAdministradorAunqueNoTengaReporteVer() throws Exception {
        when(service.facturacion()).thenReturn(
                new Facturacion("PROFESIONAL", new BigDecimal("0.80"), 9, new BigDecimal("7.20")));

        mvc.perform(get("/api/v1/reportes/facturacion")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROL_ADMINISTRADOR"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monto_mensual").value(7.20))
                .andExpect(jsonPath("$.equipos_facturables").value(9));

        mvc.perform(get("/api/v1/reportes/facturacion")
                        .with(jwt().authorities(new SimpleGrantedAuthority("REPORTE_VER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void elReporteSeEntregaEnPdf() throws Exception {
        when(service.exportarPorCliente(FormatoReporte.PDF)).thenReturn("%PDF-1.4".getBytes());

        mvc.perform(get("/api/v1/reportes/por-cliente").param("formato", "pdf")
                        .with(jwt().authorities(new SimpleGrantedAuthority("REPORTE_VER"))))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"));
    }

    @Test
    void formatoDesconocidoResponde422() throws Exception {
        mvc.perform(get("/api/v1/reportes/por-cliente").param("formato", "docx")
                        .with(jwt().authorities(new SimpleGrantedAuthority("REPORTE_VER"))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error.codigo").value("FORMATO_NO_SOPORTADO"));
    }
}
