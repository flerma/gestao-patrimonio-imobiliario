package com.techup.gestao_patrimonio_imobiliario.core.assinatura.webhook;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.techup.gestao_patrimonio_imobiliario.core.assinatura.RegrasVigencia;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.EventoPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.TipoEventoPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.enums.ProvedorPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoAssinatura;
import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoCheckout;
import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoPagamentoAssinatura;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.AssinaturaEntity;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.AssinaturaRepository;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.CheckoutAssinaturaEntity;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.CheckoutAssinaturaRepository;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.PagamentoAssinaturaEntity;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.PagamentoAssinaturaRepository;

/**
 * Aplica um evento normalizado as assinaturas. Executa dentro da transacao do
 * {@link ProcessadorEventoPagamento}. Todas as operacoes sao idempotentes:
 * reaplicar o mesmo evento (ou CONFIRMED + RECEIVED do mesmo pagamento) nao
 * duplica periodos.
 *
 * Correlacao (o Asaas nao documenta vinculo direto checkout -> assinatura):
 * checkout (id externo ou referencia) -> cliente externo (CHECKOUT_PAID)
 * -> assinatura externa (SUBSCRIPTION_CREATED: por referencia, senao por cliente)
 * -> pagamentos (campo "subscription" do pagamento).
 */
@Component
public class AplicadorEventoPagamento {

    private static final Logger log = LoggerFactory.getLogger(AplicadorEventoPagamento.class);

    private final AssinaturaRepository assinaturaRepository;
    private final CheckoutAssinaturaRepository checkoutRepository;
    private final PagamentoAssinaturaRepository pagamentoRepository;

    public AplicadorEventoPagamento(AssinaturaRepository assinaturaRepository,
                                    CheckoutAssinaturaRepository checkoutRepository,
                                    PagamentoAssinaturaRepository pagamentoRepository) {
        this.assinaturaRepository = assinaturaRepository;
        this.checkoutRepository = checkoutRepository;
        this.pagamentoRepository = pagamentoRepository;
    }

    public void aplicar(ProvedorPagamento provedor, EventoPagamento evento) {
        switch (evento.tipo()) {
            case CHECKOUT_PAGO -> checkoutPago(provedor, evento);
            case CHECKOUT_EXPIRADO -> checkoutEncerrado(provedor, evento, SituacaoCheckout.EXPIRADO);
            case CHECKOUT_CANCELADO -> checkoutEncerrado(provedor, evento, SituacaoCheckout.CANCELADO);
            case ASSINATURA_CRIADA -> assinaturaCriada(provedor, evento);
            case ASSINATURA_REMOVIDA -> assinaturaRemovida(provedor, evento);
            case PAGAMENTO_CRIADO, PAGAMENTO_CONFIRMADO, PAGAMENTO_RECEBIDO, PAGAMENTO_ATRASADO,
                    PAGAMENTO_ESTORNADO, PAGAMENTO_REMOVIDO -> pagamento(provedor, evento);
            case IGNORADO -> {
                // sem efeito no dominio
            }
        }
    }

    // ---------------------------------------------------------------- checkout

    private void checkoutPago(ProvedorPagamento provedor, EventoPagamento evento) {
        CheckoutAssinaturaEntity checkout = localizarCheckout(provedor, evento)
                .orElseThrow(() -> new EventoPendenteException(
                        "Checkout nao encontrado (id externo " + evento.idCheckoutExterno() + ")"));
        if (checkout.getAssinaturaId() != null) {
            return; // ja aplicado
        }
        LocalDateTime agora = RegrasVigencia.agora();

        Optional<AssinaturaEntity> aberta = assinaturaRepository
                .findFirstByUsuarioIdAndSituacaoInOrderByDataContratacaoDesc(checkout.getUsuarioId(), SituacaoAssinatura.ABERTAS);
        if (aberta.isPresent()) {
            // Nao deveria acontecer (a contratacao e bloqueada com assinatura aberta). Exige analise
            // manual: possivel cobranca em duplicidade a ser estornada no provedor.
            throw new IllegalStateException("Checkout " + checkout.getId() + " pago, mas o usuario "
                    + checkout.getUsuarioId() + " ja possui a assinatura aberta " + aberta.get().getId());
        }

        AssinaturaEntity assinatura = assinaturaRepository.save(AssinaturaEntity.builder()
                .id(UUID.randomUUID())
                .usuarioId(checkout.getUsuarioId())
                .plano(checkout.getPlano())
                .provedorPagamento(provedor)
                .idClienteExterno(evento.idClienteExterno())
                .valorMensal(checkout.getValor())
                .situacao(SituacaoAssinatura.AGUARDANDO_PAGAMENTO)
                .dataContratacao(agora)
                .dataAtualizacao(agora)
                .build());

        checkout.setSituacao(SituacaoCheckout.PAGO);
        checkout.setAssinaturaId(assinatura.getId());
        checkout.setIdClienteExterno(evento.idClienteExterno());
        if (checkout.getIdCheckoutExterno() == null) {
            checkout.setIdCheckoutExterno(evento.idCheckoutExterno());
        }
        checkout.setDataAtualizacao(agora);
        log.info("Checkout {} pago: assinatura {} criada para o usuario {}", checkout.getId(), assinatura.getId(),
                checkout.getUsuarioId());
    }

    private void checkoutEncerrado(ProvedorPagamento provedor, EventoPagamento evento, SituacaoCheckout situacao) {
        localizarCheckout(provedor, evento)
                .filter(c -> c.getSituacao() == SituacaoCheckout.CRIADO || c.getSituacao() == SituacaoCheckout.INCERTO)
                .ifPresent(c -> {
                    c.setSituacao(situacao);
                    c.setDataAtualizacao(RegrasVigencia.agora());
                });
    }

    private Optional<CheckoutAssinaturaEntity> localizarCheckout(ProvedorPagamento provedor, EventoPagamento evento) {
        Optional<CheckoutAssinaturaEntity> porId = evento.idCheckoutExterno() == null
                ? Optional.empty()
                : checkoutRepository.findByProvedorPagamentoAndIdCheckoutExterno(provedor, evento.idCheckoutExterno());
        return porId.or(() -> porReferencia(evento.referenciaExterna()))
                .filter(c -> c.getProvedorPagamento() == provedor);
    }

    private Optional<CheckoutAssinaturaEntity> porReferencia(String referencia) {
        if (referencia == null || referencia.isBlank()) {
            return Optional.empty();
        }
        try {
            return checkoutRepository.findById(UUID.fromString(referencia.trim()));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    // -------------------------------------------------------------- assinatura

    private void assinaturaCriada(ProvedorPagamento provedor, EventoPagamento evento) {
        if (evento.idAssinaturaExterna() == null) {
            throw new IllegalArgumentException("Evento de assinatura sem id");
        }
        Optional<AssinaturaEntity> jaVinculada =
                assinaturaRepository.findByProvedorPagamentoAndIdAssinaturaExterna(provedor, evento.idAssinaturaExterna());
        AssinaturaEntity assinatura = jaVinculada
                .or(() -> porReferencia(evento.referenciaExterna())
                        .map(CheckoutAssinaturaEntity::getAssinaturaId)
                        .flatMap(assinaturaRepository::findById)
                        .filter(a -> a.getIdAssinaturaExterna() == null))
                .or(() -> evento.idClienteExterno() == null ? Optional.empty()
                        : assinaturaRepository
                                .findFirstByProvedorPagamentoAndIdClienteExternoAndIdAssinaturaExternaIsNullAndSituacaoOrderByDataContratacaoDesc(
                                        provedor, evento.idClienteExterno(), SituacaoAssinatura.AGUARDANDO_PAGAMENTO))
                .orElseThrow(() -> new EventoPendenteException("Assinatura local ainda nao criada para a assinatura externa "
                        + evento.idAssinaturaExterna() + " (aguardando o checkout pago)"));

        assinatura.setIdAssinaturaExterna(evento.idAssinaturaExterna());
        if (assinatura.getIdClienteExterno() == null) {
            assinatura.setIdClienteExterno(evento.idClienteExterno());
        }
        if (evento.proximoVencimento() != null) {
            assinatura.setDataProximoVencimento(evento.proximoVencimento());
        }
        assinatura.setDataAtualizacao(RegrasVigencia.agora());
    }

    private void assinaturaRemovida(ProvedorPagamento provedor, EventoPagamento evento) {
        if (evento.idAssinaturaExterna() == null) {
            return;
        }
        assinaturaRepository.findByProvedorPagamentoAndIdAssinaturaExterna(provedor, evento.idAssinaturaExterna())
                .flatMap(a -> assinaturaRepository.findComBloqueioById(a.getId()))
                .ifPresent(a -> {
                    LocalDateTime agora = RegrasVigencia.agora();
                    switch (a.getSituacao()) {
                        case ATIVA, EM_ATRASO -> a.setSituacao(SituacaoAssinatura.CANCELAMENTO_SOLICITADO);
                        case AGUARDANDO_PAGAMENTO -> a.setSituacao(SituacaoAssinatura.ENCERRADA);
                        default -> {
                            return; // ja cancelada/encerrada
                        }
                    }
                    if (a.getDataCancelamento() == null) {
                        a.setDataCancelamento(agora);
                    }
                    a.setDataAtualizacao(agora);
                    log.info("Recorrencia encerrada no provedor: assinatura {} -> {}", a.getId(), a.getSituacao());
                });
    }

    // --------------------------------------------------------------- pagamento

    private void pagamento(ProvedorPagamento provedor, EventoPagamento evento) {
        if (evento.idAssinaturaExterna() == null) {
            return; // cobranca avulsa, nao pertence a uma assinatura
        }
        if (evento.idPagamentoExterno() == null) {
            throw new IllegalArgumentException("Evento de pagamento sem id");
        }
        AssinaturaEntity encontrada = assinaturaRepository
                .findByProvedorPagamentoAndIdAssinaturaExterna(provedor, evento.idAssinaturaExterna())
                .orElseThrow(() -> new EventoPendenteException(
                        "Assinatura externa " + evento.idAssinaturaExterna() + " ainda nao vinculada"));
        // Bloqueio: CONFIRMED e RECEIVED do mesmo pagamento nao podem liberar o periodo em paralelo.
        AssinaturaEntity assinatura = assinaturaRepository.findComBloqueioById(encontrada.getId()).orElseThrow();
        LocalDateTime agora = RegrasVigencia.agora();

        PagamentoAssinaturaEntity pagamento = pagamentoRepository
                .findByProvedorPagamentoAndIdPagamentoExterno(provedor, evento.idPagamentoExterno())
                .orElseGet(() -> novoPagamento(provedor, assinatura, evento, agora));
        if (evento.valor() != null) {
            pagamento.setValor(evento.valor());
        }
        if (evento.dataVencimento() != null) {
            pagamento.setDataVencimento(evento.dataVencimento());
        }
        if (evento.formaPagamento() != null) {
            pagamento.setFormaPagamento(evento.formaPagamento());
        }

        switch (evento.tipo()) {
            case PAGAMENTO_CRIADO -> atualizarProximoVencimento(assinatura, pagamento);
            case PAGAMENTO_CONFIRMADO, PAGAMENTO_RECEBIDO -> {
                if (pagamento.getSituacao() != SituacaoPagamentoAssinatura.RECEBIDO) {
                    pagamento.setSituacao(evento.tipo() == TipoEventoPagamento.PAGAMENTO_RECEBIDO
                            ? SituacaoPagamentoAssinatura.RECEBIDO
                            : SituacaoPagamentoAssinatura.CONFIRMADO);
                }
                if (pagamento.getDataPagamento() == null) {
                    pagamento.setDataPagamento(evento.dataPagamento() != null ? evento.dataPagamento() : agora);
                }
                if (!pagamento.isPeriodoLiberado()) {
                    liberarPeriodo(assinatura, pagamento);
                    pagamento.setPeriodoLiberado(true);
                }
            }
            case PAGAMENTO_ATRASADO -> {
                if (!pago(pagamento)) {
                    pagamento.setSituacao(SituacaoPagamentoAssinatura.ATRASADO);
                    if (assinatura.getSituacao() == SituacaoAssinatura.ATIVA) {
                        assinatura.setSituacao(SituacaoAssinatura.EM_ATRASO);
                    }
                }
            }
            case PAGAMENTO_ESTORNADO -> {
                pagamento.setSituacao(SituacaoPagamentoAssinatura.ESTORNADO);
                if (assinatura.getSituacao().aberta()) {
                    assinatura.setSituacao(SituacaoAssinatura.ESTORNADA);
                    assinatura.setDataExpiracaoAcesso(RegrasVigencia.hoje().minusDays(1));
                    log.warn("Pagamento {} estornado: acesso da assinatura {} encerrado. Verifique se a recorrencia "
                            + "foi removida no provedor.", pagamento.getIdPagamentoExterno(), assinatura.getId());
                }
            }
            case PAGAMENTO_REMOVIDO -> {
                if (!pago(pagamento)) {
                    pagamento.setSituacao(SituacaoPagamentoAssinatura.REMOVIDO);
                }
            }
            default -> throw new IllegalArgumentException("Tipo inesperado: " + evento.tipo());
        }

        pagamento.setDataAtualizacao(agora);
        assinatura.setDataAtualizacao(agora);
        pagamentoRepository.save(pagamento);
    }

    private PagamentoAssinaturaEntity novoPagamento(ProvedorPagamento provedor, AssinaturaEntity assinatura,
                                                    EventoPagamento evento, LocalDateTime agora) {
        if (evento.dataVencimento() == null) {
            throw new IllegalArgumentException("Pagamento " + evento.idPagamentoExterno() + " sem data de vencimento");
        }
        return PagamentoAssinaturaEntity.builder()
                .id(UUID.randomUUID())
                .assinaturaId(assinatura.getId())
                .provedorPagamento(provedor)
                .idPagamentoExterno(evento.idPagamentoExterno())
                .valor(evento.valor() != null ? evento.valor() : assinatura.getValorMensal())
                .situacao(SituacaoPagamentoAssinatura.PENDENTE)
                .dataVencimento(evento.dataVencimento())
                .periodoLiberado(false)
                .dataCriacao(agora)
                .dataAtualizacao(agora)
                .build();
    }

    private void liberarPeriodo(AssinaturaEntity assinatura, PagamentoAssinaturaEntity pagamento) {
        assinatura.setDataExpiracaoAcesso(
                RegrasVigencia.novaExpiracao(assinatura.getDataExpiracaoAcesso(), pagamento.getDataVencimento()));
        if (assinatura.getDataProximoVencimento() == null
                || !assinatura.getDataProximoVencimento().isAfter(pagamento.getDataVencimento())) {
            assinatura.setDataProximoVencimento(assinatura.getDataExpiracaoAcesso());
        }

        switch (assinatura.getSituacao()) {
            case AGUARDANDO_PAGAMENTO, ATIVA, EM_ATRASO -> assinatura.setSituacao(SituacaoAssinatura.ATIVA);
            case CANCELAMENTO_SOLICITADO -> {
                // cobranca ja emitida antes do cancelamento: estende o acesso, renovacao continua cancelada
            }
            case ENCERRADA -> {
                boolean outraAberta = assinaturaRepository
                        .findFirstByUsuarioIdAndSituacaoInOrderByDataContratacaoDesc(assinatura.getUsuarioId(), SituacaoAssinatura.ABERTAS)
                        .isPresent();
                if (outraAberta) {
                    log.warn("Pagamento {} recebido na assinatura encerrada {}, mas o usuario ja possui outra assinatura "
                            + "aberta. Avalie o estorno.", pagamento.getIdPagamentoExterno(), assinatura.getId());
                } else {
                    assinatura.setSituacao(SituacaoAssinatura.ATIVA); // pagamento em atraso quitado: reativa
                }
            }
            case ESTORNADA -> log.warn("Pagamento {} recebido na assinatura estornada {}. Avalie manualmente.",
                    pagamento.getIdPagamentoExterno(), assinatura.getId());
        }
        log.info("Periodo liberado: assinatura {} com acesso ate {}", assinatura.getId(), assinatura.getDataExpiracaoAcesso());
    }

    private static void atualizarProximoVencimento(AssinaturaEntity assinatura, PagamentoAssinaturaEntity pagamento) {
        if (!pago(pagamento) && (assinatura.getDataProximoVencimento() == null
                || pagamento.getDataVencimento().isAfter(assinatura.getDataProximoVencimento()))) {
            assinatura.setDataProximoVencimento(pagamento.getDataVencimento());
        }
    }

    private static boolean pago(PagamentoAssinaturaEntity pagamento) {
        return pagamento.getSituacao() == SituacaoPagamentoAssinatura.CONFIRMADO
                || pagamento.getSituacao() == SituacaoPagamentoAssinatura.RECEBIDO;
    }
}
