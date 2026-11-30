package com.techup.gestao_patrimonio_imobiliario.core.assinatura;

import java.time.LocalDateTime;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.CheckoutCriado;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.FalhaGatewayPagamentoException;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.GatewayPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.NovoCheckout;
import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoAssinatura;
import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoCheckout;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.AssinaturaEntity;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.AssinaturaRepository;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.CheckoutAssinaturaEntity;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.CheckoutAssinaturaRepository;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.PlanoAssinaturaEntity;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.PlanoAssinaturaRepository;
import com.techup.gestao_patrimonio_imobiliario.data.usuario.UsuarioRepository;

/**
 * Inicia a contratacao: registra a tentativa localmente e cria o checkout
 * hospedado no provedor. A liberacao do plano acontece somente quando o
 * webhook confirmar o pagamento.
 *
 * A chamada ao provedor acontece fora de transacao de banco, entre duas
 * transacoes curtas, e nunca e repetida automaticamente.
 */
@Service
public class ContratacaoAssinaturaService {

    private static final Logger log = LoggerFactory.getLogger(ContratacaoAssinaturaService.class);

    /** Janela em que uma contratacao com resultado ainda indefinido bloqueia outra tentativa. */
    private static final long MINUTOS_CONTRATACAO_EM_ANDAMENTO = 2;

    private final UsuarioRepository usuarioRepository;
    private final PlanoAssinaturaRepository planoRepository;
    private final AssinaturaRepository assinaturaRepository;
    private final CheckoutAssinaturaRepository checkoutRepository;
    private final GatewayPagamento gateway;
    private final AssinaturaPropriedades propriedades;
    private final TransactionTemplate transacao;

    public ContratacaoAssinaturaService(UsuarioRepository usuarioRepository,
                                        PlanoAssinaturaRepository planoRepository,
                                        AssinaturaRepository assinaturaRepository,
                                        CheckoutAssinaturaRepository checkoutRepository,
                                        GatewayPagamento gateway,
                                        AssinaturaPropriedades propriedades,
                                        TransactionTemplate transacao) {
        this.usuarioRepository = usuarioRepository;
        this.planoRepository = planoRepository;
        this.assinaturaRepository = assinaturaRepository;
        this.checkoutRepository = checkoutRepository;
        this.gateway = gateway;
        this.propriedades = propriedades;
        this.transacao = transacao;
    }

    public record ContratacaoIniciada(UUID idContratacao, String urlCheckout, LocalDateTime dataExpiracao) {
    }

    public ContratacaoIniciada contratar(UUID usuarioId, String codigoPlano) {
        if (!gateway.configurado()) {
            throw new GatewayPagamentoIndisponivelException();
        }

        // 1) Transacao curta com bloqueio do usuario: valida e registra a tentativa.
        CheckoutAssinaturaEntity checkout = transacao.execute(status -> reservar(usuarioId, codigoPlano));
        if (checkout.getSituacao() == SituacaoCheckout.CRIADO) {
            // Ja havia um checkout valido: reaproveita o mesmo link, sem criar nova cobranca.
            return paraResposta(checkout);
        }

        // 2) Chamada ao provedor, fora de transacao e sem retry automatico.
        CheckoutCriado criado;
        try {
            PlanoAssinaturaEntity plano = checkout.getPlano();
            criado = gateway.criarCheckout(new NovoCheckout(
                    checkout.getId(),
                    "Plano " + plano.getNome(),
                    "Assinatura mensal - Gestao Seu Patrimonio",
                    checkout.getValor(),
                    RegrasVigencia.hoje(),
                    propriedades.minutosExpiracaoCheckout()));
        } catch (FalhaGatewayPagamentoException e) {
            atualizarSituacao(checkout.getId(), SituacaoCheckout.FALHOU);
            throw e;
        }
        // ResultadoIncertoGatewayException: o checkout local permanece INCERTO; sera
        // conciliado pelo webhook (CHECKOUT_PAID) ou expirado pela manutencao.

        // 3) Registra o id externo e o link.
        return transacao.execute(status -> {
            CheckoutAssinaturaEntity c = checkoutRepository.findById(checkout.getId()).orElseThrow();
            c.setIdCheckoutExterno(criado.idExterno());
            c.setUrlCheckout(criado.url());
            c.setSituacao(SituacaoCheckout.CRIADO);
            c.setDataAtualizacao(RegrasVigencia.agora());
            log.info("Checkout {} criado no provedor {} para o usuario {}", c.getId(), c.getProvedorPagamento(), usuarioId);
            return paraResposta(checkoutRepository.save(c));
        });
    }

    private CheckoutAssinaturaEntity reservar(UUID usuarioId, String codigoPlano) {
        usuarioRepository.findComBloqueioById(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario nao encontrado"));

        assinaturaRepository.findFirstByUsuarioIdAndSituacaoInOrderByDataContratacaoDesc(usuarioId, SituacaoAssinatura.ABERTAS)
                .ifPresent(this::recusarPorAssinaturaAberta);

        LocalDateTime agora = RegrasVigencia.agora();
        var existente = checkoutRepository.findFirstByUsuarioIdAndSituacaoAndDataExpiracaoAfterOrderByDataCriacaoDesc(
                usuarioId, SituacaoCheckout.CRIADO, agora.plusMinutes(5));
        if (existente.isPresent()) {
            return existente.get();
        }
        checkoutRepository.findFirstByUsuarioIdAndSituacaoAndDataExpiracaoAfterOrderByDataCriacaoDesc(
                        usuarioId, SituacaoCheckout.INCERTO, agora)
                .filter(c -> c.getDataCriacao().isAfter(agora.minusMinutes(MINUTOS_CONTRATACAO_EM_ANDAMENTO)))
                .ifPresent(c -> {
                    throw new AssinaturaConflitoException(
                            "Ja existe uma contratacao em andamento. Aguarde alguns instantes e tente novamente.");
                });

        PlanoAssinaturaEntity plano = planoRepository.findByCodigoAndAtivoTrue(codigoPlano)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Plano nao encontrado: " + codigoPlano));

        CheckoutAssinaturaEntity checkout = CheckoutAssinaturaEntity.builder()
                .id(UUID.randomUUID())
                .usuarioId(usuarioId)
                .plano(plano)
                .provedorPagamento(gateway.provedor())
                .valor(plano.getValorMensal())
                .situacao(SituacaoCheckout.INCERTO)
                .dataCriacao(agora)
                .dataExpiracao(agora.plusMinutes(propriedades.minutosExpiracaoCheckout()))
                .dataAtualizacao(agora)
                .build();
        return checkoutRepository.save(checkout);
    }

    private void recusarPorAssinaturaAberta(AssinaturaEntity assinatura) {
        String mensagem = switch (assinatura.getSituacao()) {
            case AGUARDANDO_PAGAMENTO -> "Seu pagamento esta em processamento. Aguarde a confirmacao.";
            case CANCELAMENTO_SOLICITADO -> "Sua assinatura atual continua valida ate "
                    + assinatura.getDataExpiracaoAcesso() + ". Voce podera contratar novamente apos essa data.";
            default -> "Voce ja possui uma assinatura ativa.";
        };
        throw new AssinaturaConflitoException(mensagem);
    }

    private void atualizarSituacao(UUID checkoutId, SituacaoCheckout situacao) {
        transacao.executeWithoutResult(status -> checkoutRepository.findById(checkoutId).ifPresent(c -> {
            c.setSituacao(situacao);
            c.setDataAtualizacao(RegrasVigencia.agora());
        }));
    }

    private static ContratacaoIniciada paraResposta(CheckoutAssinaturaEntity c) {
        return new ContratacaoIniciada(c.getId(), c.getUrlCheckout(), c.getDataExpiracao());
    }
}
