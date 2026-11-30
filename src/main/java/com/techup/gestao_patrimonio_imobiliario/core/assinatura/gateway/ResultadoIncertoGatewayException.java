package com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway;

/**
 * Nao se sabe se o provedor executou a operacao (timeout, erro de rede, 5xx).
 * Nao repetir automaticamente operacoes que criam cobrancas.
 */
public class ResultadoIncertoGatewayException extends RuntimeException {

    public ResultadoIncertoGatewayException(String message, Throwable cause) {
        super(message, cause);
    }
}
