package com.techup.gestao_patrimonio_imobiliario.core.assinatura;

/** Plataforma de pagamento nao configurada neste ambiente (HTTP 503). */
public class GatewayPagamentoIndisponivelException extends RuntimeException {

    public GatewayPagamentoIndisponivelException() {
        super("Contratacao de assinaturas indisponivel no momento.");
    }
}
