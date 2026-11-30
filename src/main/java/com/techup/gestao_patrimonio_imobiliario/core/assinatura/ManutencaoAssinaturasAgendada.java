package com.techup.gestao_patrimonio_imobiliario.core.assinatura;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoAssinatura;
import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoCheckout;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.AssinaturaRepository;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.CheckoutAssinaturaRepository;

/**
 * Rotina local (sem chamadas ao provedor): expira checkouts vencidos e encerra
 * assinaturas cujo periodo de acesso terminou. Os dados do usuario nunca sao
 * excluidos - ele apenas deixa de ter o plano pago.
 */
@Component
public class ManutencaoAssinaturasAgendada {

    private static final Logger log = LoggerFactory.getLogger(ManutencaoAssinaturasAgendada.class);

    private final AssinaturaRepository assinaturaRepository;
    private final CheckoutAssinaturaRepository checkoutRepository;
    private final AssinaturaPropriedades propriedades;

    public ManutencaoAssinaturasAgendada(AssinaturaRepository assinaturaRepository,
                                         CheckoutAssinaturaRepository checkoutRepository,
                                         AssinaturaPropriedades propriedades) {
        this.assinaturaRepository = assinaturaRepository;
        this.checkoutRepository = checkoutRepository;
        this.propriedades = propriedades;
    }

    @Scheduled(cron = "${assinatura.manutencao-cron:0 15 * * * *}", zone = "America/Sao_Paulo")
    @Transactional
    public void executar() {
        LocalDateTime agora = RegrasVigencia.agora();
        LocalDate hoje = RegrasVigencia.hoje();

        checkoutRepository.findAllBySituacaoInAndDataExpiracaoBefore(
                        EnumSet.of(SituacaoCheckout.CRIADO, SituacaoCheckout.INCERTO), agora)
                .forEach(c -> {
                    c.setSituacao(SituacaoCheckout.EXPIRADO);
                    c.setDataAtualizacao(agora);
                });

        assinaturaRepository.findAllBySituacaoIn(EnumSet.of(
                        SituacaoAssinatura.ATIVA, SituacaoAssinatura.EM_ATRASO, SituacaoAssinatura.CANCELAMENTO_SOLICITADO))
                .stream()
                .filter(a -> a.getDataExpiracaoAcesso() != null)
                .filter(a -> !RegrasVigencia.temAcesso(a.getSituacao(), a.getDataExpiracaoAcesso(), hoje,
                        propriedades.diasTolerancia()))
                .forEach(a -> {
                    log.info("Assinatura {} encerrada (situacao {}, acesso ate {})", a.getId(), a.getSituacao(),
                            a.getDataExpiracaoAcesso());
                    a.setSituacao(SituacaoAssinatura.ENCERRADA);
                    a.setDataAtualizacao(agora);
                });
    }
}
