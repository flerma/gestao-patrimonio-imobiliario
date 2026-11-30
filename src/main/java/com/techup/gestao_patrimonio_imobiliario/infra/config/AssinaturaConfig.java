package com.techup.gestao_patrimonio_imobiliario.infra.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

import com.techup.gestao_patrimonio_imobiliario.core.assinatura.AssinaturaPropriedades;

/**
 * Configuracao do modulo de assinaturas. @EnableAsync habilita o processamento
 * assincrono dos webhooks (nenhum outro modulo usa @Async).
 */
@Configuration
@EnableAsync
@EnableConfigurationProperties(AssinaturaPropriedades.class)
public class AssinaturaConfig {
}
