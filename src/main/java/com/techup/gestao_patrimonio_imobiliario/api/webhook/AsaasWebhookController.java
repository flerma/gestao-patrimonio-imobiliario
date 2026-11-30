package com.techup.gestao_patrimonio_imobiliario.api.webhook;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.techup.gestao_patrimonio_imobiliario.core.assinatura.webhook.WebhookPagamentoService;
import com.techup.gestao_patrimonio_imobiliario.infra.pagamento.asaas.AsaasTradutorWebhook;

import io.swagger.v3.oas.annotations.Hidden;

/**
 * Notificacoes do Asaas. Publico para o Spring Security (sem JWT), mas exige o
 * header asaas-access-token igual a ASAAS_WEBHOOK_TOKEN (diferente da chave da API).
 */
@Hidden
@RestController
@RequestMapping("/api/webhooks/asaas")
public class AsaasWebhookController {

    private final WebhookPagamentoService servico;
    private final AsaasTradutorWebhook tradutor;

    public AsaasWebhookController(WebhookPagamentoService servico, AsaasTradutorWebhook tradutor) {
        this.servico = servico;
        this.tradutor = tradutor;
    }

    @PostMapping
    public ResponseEntity<Void> receber(
            @RequestHeader(value = "asaas-access-token", required = false) String token,
            @RequestBody(required = false) String corpo) {
        servico.registrar(tradutor, token, corpo);
        return ResponseEntity.ok().build();
    }
}
