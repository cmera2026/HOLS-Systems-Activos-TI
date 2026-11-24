package com.hols.activos.seguridad;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Las métricas solo las lee Prometheus con su usuario; health queda abierto para Render. */
@SpringBootTest(properties = {
        "app.jwt.secret=clave-de-prueba-de-32-caracteres-minimo-xx",
        "app.monitoreo.usuario=prometheus",
        "app.monitoreo.clave=clave-monitoreo-prueba"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MonitoreoActuatorTest {

    @Autowired
    private MockMvc mvc;

    @Test
    @DisplayName("health responde sin login (chequeo de Render)")
    void healthEsPublico() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("UP")));
    }

    @Test
    @DisplayName("Sin credenciales no se ven las métricas")
    void prometheusSinLoginDa401() throws Exception {
        mvc.perform(get("/actuator/prometheus")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Con clave equivocada tampoco")
    void prometheusConClaveMalaDa401() throws Exception {
        mvc.perform(get("/actuator/prometheus").with(httpBasic("prometheus", "otra")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Prometheus con su usuario recibe las métricas de la app y de la JVM")
    void prometheusConCredenciales() throws Exception {
        mvc.perform(get("/actuator/health"));
        mvc.perform(get("/actuator/prometheus").with(httpBasic("prometheus", "clave-monitoreo-prueba")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("jvm_memory_used_bytes")))
                .andExpect(content().string(containsString("hikaricp_connections")))
                .andExpect(content().string(containsString("application=\"hols-activos\"")));
    }
}
