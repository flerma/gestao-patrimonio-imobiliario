package com.techup.gestao_patrimonio_imobiliario.core.assinatura.webhook;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.techup.gestao_patrimonio_imobiliario.core.assinatura.RegrasVigencia;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.TradutorWebhookPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.TradutorWebhookPagamento.EventoRecebido;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.EventoPagamentoRepository;

/**
 * Recebe o webhook: valida o token e persiste o evento (sanitizado) de forma
 * idempotente antes de responder 200. O processamento ocorre de forma
 * assincrona apos o commit ({@link ProcessadorEventoPagamento}).
 */
@Service
public class WebhookPagamentoService {

    private static final Logger log = LoggerFactory.getLogger(WebhookPagamentoService.class);

    private final EventoPagamentoRepository eventoRepository;
    private final ApplicationEventPublisher publicador;

    public WebhookPagamentoService(EventoPagamentoRepository eventoRepository, ApplicationEventPublisher publicador) {
        this.eventoRepository = eventoRepository;
        this.publicador = publicador;
    }

    @Transactional
    public void registrar(TradutorWebhookPagamento tradutor, String token, String corpoBruto) {
        if (!tradutor.tokenValido(token)) {
            log.warn("Webhook {} recusado: token invalido", tradutor.provedor());
            throw new WebhookNaoAutorizadoException();
        }
        EventoRecebido recebido = tradutor.interpretar(corpoBruto);

        UUID id = UUID.randomUUID();
        int inseridos = eventoRepository.inserirSeNovo(id, tradutor.provedor().name(), recebido.idEvento(),
                recebido.tipoEvento(), recebido.conteudoSanitizado(), RegrasVigencia.agora());
        if (inseridos == 1) {
            publicador.publishEvent(new EventoPagamentoRegistrado(id));
        } else {
            log.info("Webhook {} duplicado ignorado: {} ({})", tradutor.provedor(), recebido.idEvento(), recebido.tipoEvento());
        }
    }
}
