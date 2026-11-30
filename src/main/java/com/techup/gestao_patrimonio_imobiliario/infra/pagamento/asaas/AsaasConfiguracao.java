package com.techup.gestao_patrimonio_imobiliario.infra.pagamento.asaas;

import java.net.URI;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(AsaasPropriedades.class)
public class AsaasConfiguracao {

    private static final Logger log = LoggerFactory.getLogger(AsaasConfiguracao.class);

    static final String HOST_PRODUCAO = "api.asaas.com";
    private static final Duration TIMEOUT_CONEXAO = Duration.ofSeconds(5);
    private static final Duration TIMEOUT_LEITURA = Duration.ofSeconds(20);

    @Bean("asaasRestClient")
    public RestClient asaasRestClient(AsaasPropriedades propriedades, Environment ambiente) {
        validarAmbiente(propriedades.urlBase(), ambiente.matchesProfiles("prod"));

        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(TIMEOUT_CONEXAO);
        fabrica.setReadTimeout(TIMEOUT_LEITURA);

        RestClient.Builder builder = RestClient.builder()
                .baseUrl(propriedades.urlBase())
                .requestFactory(fabrica)
                .defaultHeader(HttpHeaders.USER_AGENT, "GestaoSeuPatrimonio")
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
        if (temTexto(propriedades.chaveApi())) {
            builder.defaultHeader("access_token", propriedades.chaveApi());
        } else {
            log.warn("ASAAS_API_KEY nao configurada: contratacao de assinaturas desativada neste ambiente.");
        }
        if (!temTexto(propriedades.tokenWebhook())) {
            log.warn("ASAAS_WEBHOOK_TOKEN nao configurado: todos os webhooks do Asaas serao recusados (401).");
        }
        return builder.build();
    }

    /**
     * Trava de seguranca: a API de producao (cobrancas reais) so pode ser usada
     * com o perfil "prod". Em desenvolvimento/testes, apenas o Sandbox.
     */
    static void validarAmbiente(String urlBase, boolean perfilProducao) {
        if (!temTexto(urlBase)) {
            throw new IllegalStateException("integracao.asaas.url-base nao configurada");
        }
        String host = URI.create(urlBase.trim()).getHost();
        boolean producao = HOST_PRODUCAO.equalsIgnoreCase(host);
        if (producao && !perfilProducao) {
            throw new IllegalStateException("A API de producao do Asaas (" + HOST_PRODUCAO
                    + ") so pode ser usada com o perfil 'prod'. Use https://api-sandbox.asaas.com/v3 em desenvolvimento.");
        }
        log.info("Integracao Asaas apontando para {} ({})", host, producao ? "PRODUCAO" : "sandbox");
    }

    static boolean temTexto(String valor) {
        return valor != null && !valor.isBlank();
    }
}
