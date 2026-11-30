package com.techup.gestao_patrimonio_imobiliario.core.assinatura;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Regras de negocio configuraveis do modulo de assinaturas (prefixo "assinatura").
 *
 * @param diasTolerancia dias de acesso mantido apos o vencimento de uma mensalidade nao paga
 * @param minutosExpiracaoCheckout validade do link de checkout (o Asaas aceita de 10 a 1440)
 * @param maxTentativasEvento tentativas automaticas de processamento de um webhook antes de exigir analise manual
 */
@ConfigurationProperties(prefix = "assinatura")
public record AssinaturaPropriedades(
        Integer diasTolerancia,
        Integer minutosExpiracaoCheckout,
        Integer maxTentativasEvento) {

    public AssinaturaPropriedades {
        diasTolerancia = diasTolerancia == null ? 5 : diasTolerancia;
        minutosExpiracaoCheckout = minutosExpiracaoCheckout == null ? 60 : minutosExpiracaoCheckout;
        maxTentativasEvento = maxTentativasEvento == null ? 10 : maxTentativasEvento;
    }
}
