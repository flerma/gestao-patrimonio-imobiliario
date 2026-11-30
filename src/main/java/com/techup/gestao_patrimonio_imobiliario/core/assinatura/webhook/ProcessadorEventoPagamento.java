package com.techup.gestao_patrimonio_imobiliario.core.assinatura.webhook;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import com.techup.gestao_patrimonio_imobiliario.core.assinatura.AssinaturaPropriedades;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.RegrasVigencia;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.EventoPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.TradutorWebhookPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.enums.ProvedorPagamento;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.EventoPagamentoEntity;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.EventoPagamentoRepository;

/**
 * Processa os eventos persistidos: imediatamente apos o recebimento (async) e,
 * periodicamente, os que ficaram pendentes (fora de ordem ou com erro), ate o
 * limite de tentativas. Depois disso o evento fica com mensagem_erro para
 * analise manual (basta zerar "tentativas" para reprocessar).
 */
@Component
public class ProcessadorEventoPagamento {

    private static final Logger log = LoggerFactory.getLogger(ProcessadorEventoPagamento.class);
    private static final int TAMANHO_LOTE = 50;
    private static final int TAMANHO_MAX_ERRO = 2000;

    private final EventoPagamentoRepository eventoRepository;
    private final Map<ProvedorPagamento, TradutorWebhookPagamento> tradutores = new EnumMap<>(ProvedorPagamento.class);
    private final AplicadorEventoPagamento aplicador;
    private final AssinaturaPropriedades propriedades;
    private final TransactionTemplate transacao;

    public ProcessadorEventoPagamento(EventoPagamentoRepository eventoRepository,
                                      List<TradutorWebhookPagamento> tradutores,
                                      AplicadorEventoPagamento aplicador,
                                      AssinaturaPropriedades propriedades,
                                      TransactionTemplate transacao) {
        this.eventoRepository = eventoRepository;
        tradutores.forEach(t -> this.tradutores.put(t.provedor(), t));
        this.aplicador = aplicador;
        this.propriedades = propriedades;
        this.transacao = transacao;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void aoRegistrar(EventoPagamentoRegistrado registrado) {
        processar(registrado.idEvento());
    }

    @Scheduled(fixedDelayString = "${assinatura.reprocessamento-intervalo-ms:300000}", initialDelay = 60000)
    public void reprocessarPendentes() {
        List<UUID> pendentes = eventoRepository.findIdsPendentes(propriedades.maxTentativasEvento(), Limit.of(TAMANHO_LOTE));
        pendentes.forEach(this::processar);
    }

    public void processar(UUID idEvento) {
        try {
            transacao.executeWithoutResult(status -> {
                // Bloqueio da linha: o mesmo evento nunca e aplicado em paralelo (async x agendamento).
                EventoPagamentoEntity evento = eventoRepository.findComBloqueioById(idEvento).orElse(null);
                if (evento == null || evento.isProcessado()) {
                    return;
                }
                TradutorWebhookPagamento tradutor = tradutores.get(evento.getProvedorPagamento());
                if (tradutor == null) {
                    throw new IllegalStateException("Sem tradutor para o provedor " + evento.getProvedorPagamento());
                }
                EventoPagamento normalizado = tradutor.traduzir(evento.getTipoEvento(), evento.getConteudo());
                aplicador.aplicar(evento.getProvedorPagamento(), normalizado);

                evento.setProcessado(true);
                evento.setDataProcessamento(RegrasVigencia.agora());
                evento.setMensagemErro(null);
            });
        } catch (RuntimeException e) {
            registrarFalha(idEvento, e);
        }
    }

    private void registrarFalha(UUID idEvento, RuntimeException e) {
        if (e instanceof EventoPendenteException) {
            log.info("Evento de pagamento {} pendente: {}", idEvento, e.getMessage());
        } else {
            log.error("Falha ao processar evento de pagamento {}", idEvento, e);
        }
        String mensagem = e.getClass().getSimpleName() + ": " + e.getMessage();
        String truncada = mensagem.length() > TAMANHO_MAX_ERRO ? mensagem.substring(0, TAMANHO_MAX_ERRO) : mensagem;
        try {
            transacao.executeWithoutResult(status -> eventoRepository.findById(idEvento).ifPresent(evento -> {
                evento.setTentativas(evento.getTentativas() + 1);
                evento.setMensagemErro(truncada);
            }));
        } catch (RuntimeException ex) {
            log.error("Nao foi possivel registrar a falha do evento {}", idEvento, ex);
        }
    }
}
