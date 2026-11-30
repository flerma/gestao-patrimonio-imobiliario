package com.techup.gestao_patrimonio_imobiliario.core.assinatura;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.GatewayPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoAssinatura;
import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoCheckout;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.AssinaturaEntity;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.AssinaturaRepository;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.CheckoutAssinaturaEntity;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.CheckoutAssinaturaRepository;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.PagamentoAssinaturaEntity;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.PagamentoAssinaturaRepository;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.PlanoAssinaturaEntity;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.PlanoAssinaturaRepository;
import com.techup.gestao_patrimonio_imobiliario.data.imovel.ImovelRepository;
import com.techup.gestao_patrimonio_imobiliario.data.usuario.UsuarioRepository;

/** Consultas de planos/assinatura/limites e cancelamento da renovacao. */
@Service
@Transactional(readOnly = true)
public class AssinaturaService {

    private static final Logger log = LoggerFactory.getLogger(AssinaturaService.class);

    private final PlanoAssinaturaRepository planoRepository;
    private final AssinaturaRepository assinaturaRepository;
    private final CheckoutAssinaturaRepository checkoutRepository;
    private final PagamentoAssinaturaRepository pagamentoRepository;
    private final ImovelRepository imovelRepository;
    private final UsuarioRepository usuarioRepository;
    private final GatewayPagamento gateway;
    private final AssinaturaPropriedades propriedades;

    public AssinaturaService(PlanoAssinaturaRepository planoRepository,
                             AssinaturaRepository assinaturaRepository,
                             CheckoutAssinaturaRepository checkoutRepository,
                             PagamentoAssinaturaRepository pagamentoRepository,
                             ImovelRepository imovelRepository,
                             UsuarioRepository usuarioRepository,
                             GatewayPagamento gateway,
                             AssinaturaPropriedades propriedades) {
        this.planoRepository = planoRepository;
        this.assinaturaRepository = assinaturaRepository;
        this.checkoutRepository = checkoutRepository;
        this.pagamentoRepository = pagamentoRepository;
        this.imovelRepository = imovelRepository;
        this.usuarioRepository = usuarioRepository;
        this.gateway = gateway;
        this.propriedades = propriedades;
    }

    /** Assinatura mais relevante do usuario + se ela da acesso hoje + checkout ainda aberto (se houver). */
    public record SituacaoAtual(AssinaturaEntity assinatura, boolean temAcesso, CheckoutAssinaturaEntity checkoutPendente) {
    }

    /** planoVigente nulo = usuario sem plano pago; limiteImoveis nulo = ilimitado. */
    public record Limites(PlanoAssinaturaEntity planoVigente, Integer limiteImoveis, long imoveisCadastrados) {

        public boolean podeCadastrarImovel() {
            return limiteImoveis == null || imoveisCadastrados < limiteImoveis;
        }
    }

    public List<PlanoAssinaturaEntity> listarPlanos() {
        return planoRepository.findAllByAtivoTrueOrderByValorMensalAsc();
    }

    public SituacaoAtual situacaoAtual(UUID usuarioId) {
        AssinaturaEntity assinatura = assinaturaRepository
                .findFirstByUsuarioIdAndSituacaoInOrderByDataContratacaoDesc(usuarioId, SituacaoAssinatura.ABERTAS)
                .or(() -> assinaturaRepository.findFirstByUsuarioIdOrderByDataContratacaoDesc(usuarioId))
                .orElse(null);
        CheckoutAssinaturaEntity checkout = checkoutRepository
                .findFirstByUsuarioIdAndSituacaoAndDataExpiracaoAfterOrderByDataCriacaoDesc(
                        usuarioId, SituacaoCheckout.CRIADO, RegrasVigencia.agora())
                .orElse(null);
        return new SituacaoAtual(assinatura, assinatura != null && temAcesso(assinatura), checkout);
    }

    public List<PagamentoAssinaturaEntity> pagamentos(UUID usuarioId) {
        return pagamentoRepository.findAllDoUsuario(usuarioId);
    }

    /** Plano pago com acesso vigente hoje; vazio = usuario sem plano pago. */
    public Optional<PlanoAssinaturaEntity> buscarPlanoVigente(UUID usuarioId) {
        return assinaturaRepository
                .findFirstByUsuarioIdAndSituacaoInOrderByDataContratacaoDesc(usuarioId, SituacaoAssinatura.ABERTAS)
                .filter(this::temAcesso)
                .map(AssinaturaEntity::getPlano);
    }

    /**
     * Limites do plano vigente. Hoje so existe o plano Profissional (ilimitado) e
     * nao ha plano gratuito com restricoes, portanto nenhum limite e aplicado a
     * quem nao assina - o cadastro de imoveis continua funcionando como antes.
     */
    public Limites limites(UUID usuarioId) {
        PlanoAssinaturaEntity plano = buscarPlanoVigente(usuarioId).orElse(null);
        Integer limite = plano == null ? null : plano.getLimiteImoveis();
        return new Limites(plano, limite, imovelRepository.countByUsuarioId(usuarioId));
    }

    public boolean temAcesso(AssinaturaEntity assinatura) {
        return RegrasVigencia.temAcesso(assinatura.getSituacao(), assinatura.getDataExpiracaoAcesso(),
                RegrasVigencia.hoje(), propriedades.diasTolerancia());
    }

    /**
     * Interrompe as cobrancas futuras. O acesso continua ate o fim do periodo ja
     * pago; nenhum dado do usuario e excluido.
     */
    @Transactional
    public AssinaturaEntity cancelarRenovacao(UUID usuarioId) {
        usuarioRepository.findComBloqueioById(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario nao encontrado"));
        AssinaturaEntity assinatura = assinaturaRepository
                .findFirstByUsuarioIdAndSituacaoInOrderByDataContratacaoDesc(usuarioId, SituacaoAssinatura.ABERTAS)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nenhuma assinatura ativa"));

        if (assinatura.getSituacao() == SituacaoAssinatura.CANCELAMENTO_SOLICITADO) {
            return assinatura; // idempotente
        }
        if (assinatura.getIdAssinaturaExterna() == null) {
            throw new AssinaturaConflitoException(
                    "Seu pagamento ainda esta em processamento. Tente cancelar novamente em alguns minutos.");
        }
        if (!gateway.configurado()) {
            throw new GatewayPagamentoIndisponivelException();
        }

        gateway.cancelarRecorrencia(assinatura.getIdAssinaturaExterna());

        var agora = RegrasVigencia.agora();
        assinatura.setSituacao(temAcesso(assinatura)
                ? SituacaoAssinatura.CANCELAMENTO_SOLICITADO
                : SituacaoAssinatura.ENCERRADA);
        assinatura.setDataCancelamento(agora);
        assinatura.setDataAtualizacao(agora);
        log.info("Renovacao da assinatura {} cancelada pelo usuario {}", assinatura.getId(), usuarioId);
        return assinaturaRepository.save(assinatura);
    }
}
