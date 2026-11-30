package com.techup.gestao_patrimonio_imobiliario.infra.pagamento.asaas;

import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.CheckoutCriado;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.FalhaGatewayPagamentoException;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.GatewayPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.NovoCheckout;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.ResultadoIncertoGatewayException;
import com.techup.gestao_patrimonio_imobiliario.core.enums.ProvedorPagamento;

/**
 * Adaptador do Asaas (API v3). Documentacao: https://docs.asaas.com
 * Nao faz retry automatico em operacoes que criam cobrancas.
 */
@Component
public class AsaasGatewayPagamento implements GatewayPagamento {

    private static final Logger log = LoggerFactory.getLogger(AsaasGatewayPagamento.class);

    /** Limites documentados do POST /checkouts. */
    private static final int MAX_NOME_ITEM = 30;
    private static final int MAX_DESCRICAO_ITEM = 150;
    private static final int MIN_MINUTOS_EXPIRACAO = 10;
    private static final int MAX_MINUTOS_EXPIRACAO = 1440;
    private static final int MAX_CORPO_ERRO_LOG = 500;

    private final RestClient rest;
    private final AsaasPropriedades propriedades;

    public AsaasGatewayPagamento(@Qualifier("asaasRestClient") RestClient rest, AsaasPropriedades propriedades) {
        this.rest = rest;
        this.propriedades = propriedades;
    }

    @Override
    public ProvedorPagamento provedor() {
        return ProvedorPagamento.ASAAS;
    }

    @Override
    public boolean configurado() {
        return AsaasConfiguracao.temTexto(propriedades.chaveApi());
    }

    @Override
    public CheckoutCriado criarCheckout(NovoCheckout comando) {
        Map<String, Object> callback = new LinkedHashMap<>();
        callback.put("successUrl", propriedades.urlSucesso());
        callback.put("cancelUrl", propriedades.urlCancelamento());
        if (AsaasConfiguracao.temTexto(propriedades.urlExpiracao())) {
            callback.put("expiredUrl", propriedades.urlExpiracao());
        }

        Map<String, Object> item = new LinkedHashMap<>();
        item.put("name", truncar(comando.nomeItem(), MAX_NOME_ITEM));
        item.put("description", truncar(comando.descricaoItem(), MAX_DESCRICAO_ITEM));
        item.put("quantity", 1);
        item.put("value", comando.valorMensal());

        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("billingTypes", List.of("CREDIT_CARD"));
        corpo.put("chargeTypes", List.of("RECURRENT"));
        corpo.put("minutesToExpire",
                Math.max(MIN_MINUTOS_EXPIRACAO, Math.min(MAX_MINUTOS_EXPIRACAO, comando.minutosExpiracao())));
        corpo.put("externalReference", comando.referencia().toString());
        corpo.put("callback", callback);
        corpo.put("items", List.of(item));
        corpo.put("subscription", Map.of(
                "cycle", "MONTHLY",
                "nextDueDate", comando.primeiroVencimento().format(DateTimeFormatter.ISO_LOCAL_DATE)));

        try {
            RespostaCheckout resposta = rest.post()
                    .uri("/checkouts")
                    .body(corpo)
                    .retrieve()
                    .body(RespostaCheckout.class);
            if (resposta == null || !AsaasConfiguracao.temTexto(resposta.id()) || !AsaasConfiguracao.temTexto(resposta.link())) {
                throw new ResultadoIncertoGatewayException("Asaas respondeu sem id/link do checkout", null);
            }
            return new CheckoutCriado(resposta.id(), resposta.link());
        } catch (HttpClientErrorException e) {
            log.warn("Asaas recusou a criacao do checkout {} (HTTP {}): {}", comando.referencia(),
                    e.getStatusCode().value(), resumir(e.getResponseBodyAsString()));
            throw new FalhaGatewayPagamentoException("Nao foi possivel iniciar o pagamento. Tente novamente mais tarde.", e);
        } catch (HttpServerErrorException | ResourceAccessException e) {
            log.error("Resultado incerto ao criar o checkout {} no Asaas: {}", comando.referencia(), e.getMessage());
            throw new ResultadoIncertoGatewayException(
                    "Nao foi possivel confirmar o inicio do pagamento. Aguarde alguns minutos e tente novamente.", e);
        }
    }

    @Override
    public void cancelarRecorrencia(String idAssinaturaExterna) {
        try {
            rest.delete()
                    .uri("/subscriptions/{id}", idAssinaturaExterna)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Assinatura {} removida no Asaas", idAssinaturaExterna);
        } catch (HttpClientErrorException.NotFound e) {
            log.info("Assinatura {} ja nao existe no Asaas; cancelamento considerado concluido", idAssinaturaExterna);
        } catch (HttpClientErrorException e) {
            log.warn("Asaas recusou o cancelamento da assinatura {} (HTTP {}): {}", idAssinaturaExterna,
                    e.getStatusCode().value(), resumir(e.getResponseBodyAsString()));
            throw new FalhaGatewayPagamentoException("Nao foi possivel cancelar a assinatura. Tente novamente mais tarde.", e);
        } catch (HttpServerErrorException | ResourceAccessException e) {
            log.error("Resultado incerto ao cancelar a assinatura {} no Asaas: {}", idAssinaturaExterna, e.getMessage());
            throw new ResultadoIncertoGatewayException(
                    "Nao foi possivel confirmar o cancelamento. Tente novamente em alguns minutos.", e);
        }
    }

    private static String truncar(String texto, int max) {
        return texto == null || texto.length() <= max ? texto : texto.substring(0, max);
    }

    private static String resumir(String corpo) {
        return corpo == null || corpo.length() <= MAX_CORPO_ERRO_LOG ? corpo : corpo.substring(0, MAX_CORPO_ERRO_LOG) + "...";
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RespostaCheckout(String id, String link, String status) {
    }
}
