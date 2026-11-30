package com.techup.gestao_patrimonio_imobiliario.infra.pagamento.asaas;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "integracao.asaas")
public record AsaasPropriedades(
        String urlBase,
        String chaveApi,
        String tokenWebhook,
        String urlSucesso,
        String urlCancelamento,
        String urlExpiracao) {
}
