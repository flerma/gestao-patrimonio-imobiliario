package com.techup.gestao_patrimonio_imobiliario;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Postgres temporario para testes de integracao: sobe um container descartavel
 * (mesma versao de producao) e o @ServiceConnection substitui automaticamente
 * spring.datasource.* - o banco local de desenvolvimento nunca e usado.
 * Exige Docker em execucao.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:16-alpine"));
    }
}
