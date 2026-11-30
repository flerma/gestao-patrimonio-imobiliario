package com.techup.gestao_patrimonio_imobiliario.infra.pagamento.asaas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.EventoPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.TipoEventoPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.TradutorWebhookPagamento.EventoRecebido;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.WebhookInvalidoException;

import tools.jackson.databind.json.JsonMapper;

class AsaasTradutorWebhookTest {

    private static final String TOKEN = "token-webhook-de-teste";

    private final AsaasTradutorWebhook tradutor = new AsaasTradutorWebhook(
            JsonMapper.builder().build(),
            new AsaasPropriedades("https://api-sandbox.asaas.com/v3", "chave", TOKEN, "s", "c", "e"));

    /** Formato documentado do Asaas, com dados pessoais que devem ser descartados. */
    private static final String PAGAMENTO_CONFIRMADO = """
            {
              "id": "evt_05b708f961d739ea7eba7e4db318f621&368604920",
              "event": "PAYMENT_CONFIRMED",
              "dateCreated": "2026-11-30 10:00:00",
              "account": { "id": "acc_1", "ownerId": null },
              "payment": {
                "object": "payment",
                "id": "pay_080225913252",
                "customer": "cus_G7Dvo4iphUNk",
                "subscription": "sub_m5gdy1upm25fbwgx",
                "value": 29.90,
                "netValue": 28.41,
                "status": "CONFIRMED",
                "dueDate": "2026-11-30",
                "paymentDate": null,
                "confirmedDate": "2026-11-30",
                "billingType": "CREDIT_CARD",
                "description": "Plano Profissional",
                "creditCard": { "creditCardNumber": "8829", "creditCardBrand": "MASTERCARD", "creditCardToken": "tok" },
                "customerName": "Fulano de Tal",
                "cpfCnpj": "12345678909",
                "email": "fulano@example.com"
              }
            }
            """;

    @Test
    void tokenValidoSomenteQuandoIgualAoConfigurado() {
        assertTrue(tradutor.tokenValido(TOKEN));
        assertFalse(tradutor.tokenValido("outro"));
        assertFalse(tradutor.tokenValido(null));
        assertFalse(tradutor.tokenValido(""));
    }

    @Test
    void tokenNaoConfiguradoRecusaTudo() {
        AsaasTradutorWebhook semToken = new AsaasTradutorWebhook(JsonMapper.builder().build(),
                new AsaasPropriedades("https://api-sandbox.asaas.com/v3", "chave", "", "s", "c", "e"));
        assertFalse(semToken.tokenValido(""));
        assertFalse(semToken.tokenValido("qualquer"));
    }

    @Test
    void interpretarSanitizaDadosPessoais() {
        EventoRecebido recebido = tradutor.interpretar(PAGAMENTO_CONFIRMADO);

        assertEquals("evt_05b708f961d739ea7eba7e4db318f621&368604920", recebido.idEvento());
        assertEquals("PAYMENT_CONFIRMED", recebido.tipoEvento());
        String conteudo = recebido.conteudoSanitizado();
        assertTrue(conteudo.contains("pay_080225913252"));
        assertTrue(conteudo.contains("sub_m5gdy1upm25fbwgx"));
        for (String proibido : new String[] {"creditCard", "8829", "Fulano", "12345678909", "fulano@example.com",
                "account", "netValue", "description"}) {
            assertFalse(conteudo.contains(proibido), "conteudo sanitizado contem " + proibido);
        }
    }

    @Test
    void traduzPagamentoConfirmado() {
        EventoRecebido recebido = tradutor.interpretar(PAGAMENTO_CONFIRMADO);
        EventoPagamento evento = tradutor.traduzir(recebido.tipoEvento(), recebido.conteudoSanitizado());

        assertEquals(TipoEventoPagamento.PAGAMENTO_CONFIRMADO, evento.tipo());
        assertEquals("pay_080225913252", evento.idPagamentoExterno());
        assertEquals("sub_m5gdy1upm25fbwgx", evento.idAssinaturaExterna());
        assertEquals("cus_G7Dvo4iphUNk", evento.idClienteExterno());
        assertEquals(0, new BigDecimal("29.90").compareTo(evento.valor()));
        assertEquals(LocalDate.of(2026, 11, 30), evento.dataVencimento());
        assertEquals(LocalDate.of(2026, 11, 30).atStartOfDay(), evento.dataPagamento());
        assertEquals("CREDIT_CARD", evento.formaPagamento());
    }

    @Test
    void traduzCheckoutPagoEAssinaturaCriada() {
        EventoRecebido checkout = tradutor.interpretar("""
                {"id":"evt_1","event":"CHECKOUT_PAID","dateCreated":"2026-11-30 10:00:00",
                 "checkout":{"id":"2bd251f0-09b2-44ff-8a0c-a5cb29e5bbda","status":"PAID","customer":"cus_1",
                             "externalReference":"5f1c7a8e-3b2d-4c61-9a0e-7d4b2f6c1a99",
                             "customerData":{"name":"Fulano","cpfCnpj":"12345678909"}}}
                """);
        assertFalse(checkout.conteudoSanitizado().contains("12345678909"));
        EventoPagamento pago = tradutor.traduzir(checkout.tipoEvento(), checkout.conteudoSanitizado());
        assertEquals(TipoEventoPagamento.CHECKOUT_PAGO, pago.tipo());
        assertEquals("2bd251f0-09b2-44ff-8a0c-a5cb29e5bbda", pago.idCheckoutExterno());
        assertEquals("cus_1", pago.idClienteExterno());
        assertEquals("5f1c7a8e-3b2d-4c61-9a0e-7d4b2f6c1a99", pago.referenciaExterna());

        EventoRecebido assinatura = tradutor.interpretar("""
                {"id":"evt_2","event":"SUBSCRIPTION_CREATED",
                 "subscription":{"object":"subscription","id":"sub_1","customer":"cus_1","value":29.9,
                                 "nextDueDate":"2026-12-30","cycle":"MONTHLY","status":"ACTIVE"}}
                """);
        EventoPagamento criada = tradutor.traduzir(assinatura.tipoEvento(), assinatura.conteudoSanitizado());
        assertEquals(TipoEventoPagamento.ASSINATURA_CRIADA, criada.tipo());
        assertEquals("sub_1", criada.idAssinaturaExterna());
        assertEquals(LocalDate.of(2026, 12, 30), criada.proximoVencimento());
        assertNull(criada.referenciaExterna());
    }

    @Test
    void eventoDesconhecidoEIgnorado() {
        EventoRecebido r = tradutor.interpretar("{\"id\":\"evt_3\",\"event\":\"INVOICE_CREATED\"}");
        assertEquals(TipoEventoPagamento.IGNORADO, tradutor.traduzir(r.tipoEvento(), r.conteudoSanitizado()).tipo());
    }

    @Test
    void corpoInvalidoELancado() {
        assertThrows(WebhookInvalidoException.class, () -> tradutor.interpretar(null));
        assertThrows(WebhookInvalidoException.class, () -> tradutor.interpretar("nao e json"));
        assertThrows(WebhookInvalidoException.class, () -> tradutor.interpretar("[]"));
        assertThrows(WebhookInvalidoException.class, () -> tradutor.interpretar("{\"event\":\"PAYMENT_CONFIRMED\"}"));
        assertThrows(WebhookInvalidoException.class, () -> tradutor.interpretar("{\"id\":\"evt_4\"}"));
    }
}
