package com.hols.activos;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Levanta el contexto completo contra una BD real (Supabase o PostgreSQL local
 * con HS_BD_01_esquema.sql). Solo corre si DATABASE_URL está definida.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "DATABASE_URL", matches = ".+")
class HolsSystemsActivosTiApplicationTests {

	@Test
	void contextLoads() {
	}

}
