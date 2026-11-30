package com.techup.gestao_patrimonio_imobiliario.api.assinatura;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.techup.gestao_patrimonio_imobiliario.core.assinatura.AssinaturaConflitoException;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.GatewayPagamentoIndisponivelException;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.FalhaGatewayPagamentoException;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.ResultadoIncertoGatewayException;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.WebhookInvalidoException;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.webhook.WebhookNaoAutorizadoException;

/**
 * Excecoes do modulo de assinaturas e do webhook de pagamento. Escopo restrito
 * a estes pacotes, como nos demais handlers da aplicacao.
 */
@RestControllerAdvice(basePackages = {
        "com.techup.gestao_patrimonio_imobiliario.api.assinatura",
        "com.techup.gestao_patrimonio_imobiliario.api.webhook"})
public class AssinaturaExceptionHandler {

    @ExceptionHandler(AssinaturaConflitoException.class)
    public ResponseEntity<ErroResponse> conflito(AssinaturaConflitoException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErroResponse(ex.getMessage()));
    }

    @ExceptionHandler(GatewayPagamentoIndisponivelException.class)
    public ResponseEntity<ErroResponse> indisponivel(GatewayPagamentoIndisponivelException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(new ErroResponse(ex.getMessage()));
    }

    @ExceptionHandler(FalhaGatewayPagamentoException.class)
    public ResponseEntity<ErroResponse> falhaGateway(FalhaGatewayPagamentoException ex) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(new ErroResponse(ex.getMessage()));
    }

    @ExceptionHandler(ResultadoIncertoGatewayException.class)
    public ResponseEntity<ErroResponse> resultadoIncerto(ResultadoIncertoGatewayException ex) {
        return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT).body(new ErroResponse(ex.getMessage()));
    }

    @ExceptionHandler(WebhookNaoAutorizadoException.class)
    public ResponseEntity<Void> webhookNaoAutorizado() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    @ExceptionHandler(WebhookInvalidoException.class)
    public ResponseEntity<ErroResponse> webhookInvalido(WebhookInvalidoException ex) {
        return ResponseEntity.badRequest().body(new ErroResponse(ex.getMessage()));
    }

    public record ErroResponse(String message) {
    }
}
