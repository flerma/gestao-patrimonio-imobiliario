package com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway;

public class WebhookInvalidoException extends RuntimeException {

    public WebhookInvalidoException(String message) {
        super(message);
    }
}
