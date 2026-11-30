package com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway;

/** O provedor respondeu recusando a operacao (erro definitivo, nao adianta repetir igual). */
public class FalhaGatewayPagamentoException extends RuntimeException {

    public FalhaGatewayPagamentoException(String message) {
        super(message);
    }

    public FalhaGatewayPagamentoException(String message, Throwable cause) {
        super(message, cause);
    }
}
