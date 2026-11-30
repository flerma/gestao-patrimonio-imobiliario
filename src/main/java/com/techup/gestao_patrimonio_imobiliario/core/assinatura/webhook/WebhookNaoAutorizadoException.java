package com.techup.gestao_patrimonio_imobiliario.core.assinatura.webhook;

/** Token do webhook ausente ou diferente do configurado (HTTP 401). */
public class WebhookNaoAutorizadoException extends RuntimeException {

    public WebhookNaoAutorizadoException() {
        super("Token de webhook invalido.");
    }
}
