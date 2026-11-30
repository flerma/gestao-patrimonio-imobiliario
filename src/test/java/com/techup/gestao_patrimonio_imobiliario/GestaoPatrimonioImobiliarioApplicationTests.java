package com.techup.gestao_patrimonio_imobiliario;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Sobe o contexto completo contra um Postgres temporario (Testcontainers):
 * valida as migrations do Liquibase e o mapeamento JPA (ddl-auto: validate).
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class GestaoPatrimonioImobiliarioApplicationTests {

	@Test
	void contextLoads() {
	}

}
