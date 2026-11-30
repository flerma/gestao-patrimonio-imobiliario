package com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway;

import com.techup.gestao_patrimonio_imobiliario.core.enums.ProvedorPagamento;

/**
 * Porta de saida para a plataforma de pagamento. O dominio de assinaturas so
 * conhece esta interface; cada plataforma (hoje o Asaas) tem um adaptador em
 * infra.pagamento. Para trocar de plataforma basta implementar outro adaptador
 * (e o respectivo {@link TradutorWebhookPagamento}).
 */
public interface GatewayPagamento {

    ProvedorPagamento provedor();

    /** false quando as credenciais nao estao configuradas (ex.: ambiente local). */
    boolean configurado();

    /**
     * Cria o checkout hospedado de assinatura recorrente.
     * NAO deve ser repetida automaticamente: em caso de resultado incerto lanca
     * {@link ResultadoIncertoGatewayException} e a conciliacao fica a cargo dos webhooks.
     *
     * @throws FalhaGatewayPagamentoException quando o provedor recusa a requisicao
     * @throws ResultadoIncertoGatewayException em timeout/erro de rede/5xx
     */
    CheckoutCriado criarCheckout(NovoCheckout comando);

    /** Interrompe as cobrancas futuras. Idempotente: assinatura ja removida no provedor nao e erro. */
    void cancelarRecorrencia(String idAssinaturaExterna);
}
