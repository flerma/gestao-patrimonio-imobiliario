package com.techup.gestao_patrimonio_imobiliario.infra.pagamento.asaas;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.CheckoutCriado;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.FalhaGatewayPagamentoException;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.NovoCheckout;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.ResultadoIncertoGatewayException;

/** Nenhuma chamada real: o RestClient e ligado a um servidor simulado. */
class AsaasGatewayPagamentoTest {

    private static final String BASE = "https://api-sandbox.asaas.com/v3";

    private MockRestServiceServer servidor;
    private AsaasGatewayPagamento gateway;

    @BeforeEach
    void configurar() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(BASE)
                .defaultHeader("access_token", "chave-sandbox");
        servidor = MockRestServiceServer.bindTo(builder).build();
        gateway = new AsaasGatewayPagamento(builder.build(), new AsaasPropriedades(BASE, "chave-sandbox", "tk",
                "https://site/assinatura/sucesso", "https://site/assinatura/cancelada", "https://site/assinatura/expirada"));
    }

    private static NovoCheckout comando(UUID referencia) {
        return new NovoCheckout(referencia, "Plano Profissional", "Assinatura mensal", new BigDecimal("29.90"),
                LocalDate.of(2026, 11, 30), 60);
    }

    @Test
    void criaCheckoutRecorrenteMensal() {
        UUID referencia = UUID.randomUUID();
        servidor.expect(requestTo(BASE + "/checkouts"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("access_token", "chave-sandbox"))
                .andExpect(jsonPath("$.billingTypes[0]").value("CREDIT_CARD"))
                .andExpect(jsonPath("$.chargeTypes[0]").value("RECURRENT"))
                .andExpect(jsonPath("$.minutesToExpire").value(60))
                .andExpect(jsonPath("$.externalReference").value(referencia.toString()))
                .andExpect(jsonPath("$.callback.successUrl").value("https://site/assinatura/sucesso"))
                .andExpect(jsonPath("$.callback.cancelUrl").value("https://site/assinatura/cancelada"))
                .andExpect(jsonPath("$.callback.expiredUrl").value("https://site/assinatura/expirada"))
                .andExpect(jsonPath("$.items[0].name").value("Plano Profissional"))
                .andExpect(jsonPath("$.items[0].quantity").value(1))
                .andExpect(jsonPath("$.items[0].value").value(29.90))
                .andExpect(jsonPath("$.subscription.cycle").value("MONTHLY"))
                .andExpect(jsonPath("$.subscription.nextDueDate").value("2026-11-30"))
                .andRespond(withSuccess("""
                        {"id":"chk_123","link":"https://sandbox.asaas.com/checkoutSession/show/chk_123","status":"ACTIVE"}
                        """, MediaType.APPLICATION_JSON));

        CheckoutCriado criado = gateway.criarCheckout(comando(referencia));

        assertEquals("chk_123", criado.idExterno());
        assertEquals("https://sandbox.asaas.com/checkoutSession/show/chk_123", criado.url());
        servidor.verify();
    }

    @Test
    void recusaDoAsaasViraFalhaDefinitiva() {
        servidor.expect(requestTo(BASE + "/checkouts"))
                .andRespond(withBadRequest().contentType(MediaType.APPLICATION_JSON)
                        .body("{\"errors\":[{\"code\":\"invalid_value\",\"description\":\"Valor invalido\"}]}"));
        assertThrows(FalhaGatewayPagamentoException.class, () -> gateway.criarCheckout(comando(UUID.randomUUID())));
    }

    @Test
    void erro5xxViraResultadoIncertoSemRetry() {
        servidor.expect(org.springframework.test.web.client.ExpectedCount.once(), requestTo(BASE + "/checkouts"))
                .andRespond(withServerError());
        assertThrows(ResultadoIncertoGatewayException.class, () -> gateway.criarCheckout(comando(UUID.randomUUID())));
        servidor.verify(); // exatamente uma chamada
    }

    @Test
    void cancelaRecorrencia() {
        servidor.expect(requestTo(BASE + "/subscriptions/sub_1"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withSuccess("{\"deleted\":true,\"id\":\"sub_1\"}", MediaType.APPLICATION_JSON));
        assertDoesNotThrow(() -> gateway.cancelarRecorrencia("sub_1"));
        servidor.verify();
    }

    @Test
    void cancelarAssinaturaInexistenteNaoEErro() {
        servidor.expect(requestTo(BASE + "/subscriptions/sub_x")).andRespond(withResourceNotFound());
        assertDoesNotThrow(() -> gateway.cancelarRecorrencia("sub_x"));
    }

    @Test
    void configuradoSomenteComChave() {
        assertTrue(gateway.configurado());
        AsaasGatewayPagamento semChave = new AsaasGatewayPagamento(RestClient.create(),
                new AsaasPropriedades(BASE, "", "", "", "", ""));
        assertFalse(semChave.configurado());
    }

    @Test
    void producaoSomenteComPerfilProd() {
        assertThrows(IllegalStateException.class,
                () -> AsaasConfiguracao.validarAmbiente("https://api.asaas.com/v3", false));
        assertDoesNotThrow(() -> AsaasConfiguracao.validarAmbiente("https://api.asaas.com/v3", true));
        assertDoesNotThrow(() -> AsaasConfiguracao.validarAmbiente(BASE, false));
    }
}
