package com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway;

import com.techup.gestao_patrimonio_imobiliario.core.enums.ProvedorPagamento;

/**
 * Porta de entrada dos webhooks: converte o formato proprietario de cada
 * plataforma em {@link EventoPagamento} neutro.
 */
public interface TradutorWebhookPagamento {

    ProvedorPagamento provedor();

    /** Compara em tempo constante o token recebido com o configurado. Token nao configurado = sempre false. */
    boolean tokenValido(String tokenRecebido);

    /**
     * Le o corpo bruto, extrai id e tipo do evento e devolve o conteudo ja
     * sanitizado (sem dados pessoais) para ser persistido.
     *
     * @throws WebhookInvalidoException quando o corpo nao e um evento valido
     */
    EventoRecebido interpretar(String corpoBruto);

    /** Converte o conteudo sanitizado (persistido) no evento neutro de dominio. */
    EventoPagamento traduzir(String tipoEvento, String conteudoSanitizado);

    record EventoRecebido(String idEvento, String tipoEvento, String conteudoSanitizado) {
    }
}
