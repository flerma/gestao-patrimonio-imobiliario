package com.techup.gestao_patrimonio_imobiliario.infra.pagamento.asaas;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.EventoPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.TipoEventoPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.TradutorWebhookPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.WebhookInvalidoException;
import com.techup.gestao_patrimonio_imobiliario.core.enums.ProvedorPagamento;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Traduz os webhooks do Asaas. Envelope: { id, event, dateCreated, payment | subscription | checkout }.
 * Somente campos tecnicos de uma lista permitida sao mantidos (o objeto do
 * cliente, nome, CPF/CNPJ, e-mail, telefone, endereco e dados de cartao sao descartados).
 */
@Component
public class AsaasTradutorWebhook implements TradutorWebhookPagamento {

    private static final int MAX_ID_EVENTO = 200;
    private static final int MAX_TIPO_EVENTO = 100;

    /** Campos preservados por objeto do envelope. "customer" aqui e o id do cliente (cus_...), nao dados pessoais. */
    private static final Map<String, List<String>> CAMPOS_PERMITIDOS = new LinkedHashMap<>();

    static {
        CAMPOS_PERMITIDOS.put("payment", List.of("object", "id", "customer", "subscription", "value", "status",
                "dueDate", "originalDueDate", "paymentDate", "clientPaymentDate", "confirmedDate", "billingType",
                "externalReference", "deleted"));
        CAMPOS_PERMITIDOS.put("subscription", List.of("object", "id", "customer", "status", "value", "nextDueDate",
                "cycle", "billingType", "externalReference", "deleted"));
        CAMPOS_PERMITIDOS.put("checkout", List.of("id", "status", "customer", "externalReference"));
    }

    private final ObjectMapper mapper;
    private final AsaasPropriedades propriedades;

    public AsaasTradutorWebhook(ObjectMapper mapper, AsaasPropriedades propriedades) {
        this.mapper = mapper;
        this.propriedades = propriedades;
    }

    @Override
    public ProvedorPagamento provedor() {
        return ProvedorPagamento.ASAAS;
    }

    @Override
    public boolean tokenValido(String tokenRecebido) {
        String esperado = propriedades.tokenWebhook();
        if (!AsaasConfiguracao.temTexto(esperado) || tokenRecebido == null) {
            return false;
        }
        return MessageDigest.isEqual(
                esperado.getBytes(StandardCharsets.UTF_8),
                tokenRecebido.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public EventoRecebido interpretar(String corpoBruto) {
        JsonNode raiz = ler(corpoBruto);
        if (raiz == null || !raiz.isObject()) {
            throw new WebhookInvalidoException("Corpo do webhook nao e um objeto JSON");
        }
        String id = texto(raiz, "id");
        String tipo = texto(raiz, "event");
        if (id == null || id.isBlank() || id.length() > MAX_ID_EVENTO) {
            throw new WebhookInvalidoException("Webhook sem id de evento valido");
        }
        if (tipo == null || tipo.isBlank() || tipo.length() > MAX_TIPO_EVENTO) {
            throw new WebhookInvalidoException("Webhook sem tipo de evento valido");
        }

        ObjectNode sanitizado = mapper.createObjectNode();
        sanitizado.put("id", id);
        sanitizado.put("event", tipo);
        String dataCriacao = texto(raiz, "dateCreated");
        if (dataCriacao != null) {
            sanitizado.put("dateCreated", dataCriacao);
        }
        CAMPOS_PERMITIDOS.forEach((objeto, campos) -> {
            JsonNode origem = raiz.get(objeto);
            if (origem != null && origem.isObject()) {
                ObjectNode destino = sanitizado.putObject(objeto);
                for (String campo : campos) {
                    JsonNode valor = origem.get(campo);
                    if (valor != null && valor.isValueNode()) {
                        destino.set(campo, valor);
                    }
                }
            }
        });
        return new EventoRecebido(id, tipo, mapper.writeValueAsString(sanitizado));
    }

    @Override
    public EventoPagamento traduzir(String tipoEvento, String conteudoSanitizado) {
        JsonNode raiz = ler(conteudoSanitizado);
        return switch (tipoEvento) {
            case "CHECKOUT_PAID" -> checkout(raiz, TipoEventoPagamento.CHECKOUT_PAGO);
            case "CHECKOUT_EXPIRED" -> checkout(raiz, TipoEventoPagamento.CHECKOUT_EXPIRADO);
            case "CHECKOUT_CANCELED" -> checkout(raiz, TipoEventoPagamento.CHECKOUT_CANCELADO);
            case "SUBSCRIPTION_CREATED" -> assinatura(raiz, TipoEventoPagamento.ASSINATURA_CRIADA);
            case "SUBSCRIPTION_DELETED", "SUBSCRIPTION_INACTIVATED" -> assinatura(raiz, TipoEventoPagamento.ASSINATURA_REMOVIDA);
            case "PAYMENT_CREATED" -> pagamento(raiz, TipoEventoPagamento.PAGAMENTO_CRIADO);
            case "PAYMENT_CONFIRMED" -> pagamento(raiz, TipoEventoPagamento.PAGAMENTO_CONFIRMADO);
            case "PAYMENT_RECEIVED" -> pagamento(raiz, TipoEventoPagamento.PAGAMENTO_RECEBIDO);
            case "PAYMENT_OVERDUE" -> pagamento(raiz, TipoEventoPagamento.PAGAMENTO_ATRASADO);
            case "PAYMENT_REFUNDED" -> pagamento(raiz, TipoEventoPagamento.PAGAMENTO_ESTORNADO);
            case "PAYMENT_DELETED" -> pagamento(raiz, TipoEventoPagamento.PAGAMENTO_REMOVIDO);
            default -> EventoPagamento.ignorado();
        };
    }

    private static EventoPagamento checkout(JsonNode raiz, TipoEventoPagamento tipo) {
        JsonNode c = raiz.path("checkout");
        return new EventoPagamento(tipo, texto(c, "id"), texto(c, "customer"), null, texto(c, "externalReference"),
                null, null, null, null, null, null);
    }

    private static EventoPagamento assinatura(JsonNode raiz, TipoEventoPagamento tipo) {
        JsonNode s = raiz.path("subscription");
        return new EventoPagamento(tipo, null, texto(s, "customer"), texto(s, "id"), texto(s, "externalReference"),
                null, decimal(s, "value"), null, null, data(s, "nextDueDate"), texto(s, "billingType"));
    }

    private static EventoPagamento pagamento(JsonNode raiz, TipoEventoPagamento tipo) {
        JsonNode p = raiz.path("payment");
        LocalDate dataPagamento = primeiraData(p, "paymentDate", "clientPaymentDate", "confirmedDate");
        return new EventoPagamento(tipo, null, texto(p, "customer"), texto(p, "subscription"),
                texto(p, "externalReference"), texto(p, "id"), decimal(p, "value"), data(p, "dueDate"),
                dataPagamento == null ? null : dataPagamento.atStartOfDay(), null, texto(p, "billingType"));
    }

    private JsonNode ler(String json) {
        if (json == null || json.isBlank()) {
            throw new WebhookInvalidoException("Corpo do webhook vazio");
        }
        try {
            return mapper.readTree(json);
        } catch (JacksonException e) {
            throw new WebhookInvalidoException("Corpo do webhook nao e JSON valido");
        }
    }

    private static String texto(JsonNode no, String campo) {
        JsonNode valor = no == null ? null : no.get(campo);
        if (valor == null || valor.isNull() || !valor.isValueNode()) {
            return null;
        }
        String texto = valor.asString();
        return texto.isBlank() ? null : texto;
    }

    private static BigDecimal decimal(JsonNode no, String campo) {
        JsonNode valor = no.get(campo);
        if (valor == null || valor.isNull()) {
            return null;
        }
        if (valor.isNumber()) {
            return valor.decimalValue();
        }
        try {
            return new BigDecimal(valor.asString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Datas do Asaas: "yyyy-MM-dd" (ou "yyyy-MM-dd HH:mm:ss"; so a data e usada). */
    private static LocalDate data(JsonNode no, String campo) {
        String texto = texto(no, campo);
        if (texto == null || texto.length() < 10) {
            return null;
        }
        try {
            return LocalDate.parse(texto.substring(0, 10));
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static LocalDate primeiraData(JsonNode no, String... campos) {
        for (String campo : campos) {
            LocalDate data = data(no, campo);
            if (data != null) {
                return data;
            }
        }
        return null;
    }
}
