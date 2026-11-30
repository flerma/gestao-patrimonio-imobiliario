package com.techup.gestao_patrimonio_imobiliario.api.assinatura;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.techup.gestao_patrimonio_imobiliario.core.assinatura.AssinaturaService.SituacaoAtual;
import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoAssinatura;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.AssinaturaEntity;

/**
 * Assinatura atual do usuario. possuiAssinatura=false quando ele nunca assinou.
 * urlCheckoutPendente: link de um checkout iniciado e ainda valido (para retomar o pagamento).
 */
public record AssinaturaResponse(
        boolean possuiAssinatura,
        boolean temAcesso,
        SituacaoAssinatura situacao,
        PlanoResponse plano,
        BigDecimal valorMensal,
        LocalDateTime dataContratacao,
        LocalDate dataProximoVencimento,
        LocalDate dataExpiracaoAcesso,
        LocalDateTime dataCancelamento,
        boolean renovacaoAutomatica,
        boolean podeCancelar,
        String urlCheckoutPendente) {

    public static AssinaturaResponse from(SituacaoAtual atual) {
        String urlPendente = atual.checkoutPendente() == null ? null : atual.checkoutPendente().getUrlCheckout();
        AssinaturaEntity a = atual.assinatura();
        if (a == null) {
            return new AssinaturaResponse(false, false, null, null, null, null, null, null, null, false, false, urlPendente);
        }
        boolean renovacao = a.getSituacao() == SituacaoAssinatura.ATIVA
                || a.getSituacao() == SituacaoAssinatura.EM_ATRASO
                || a.getSituacao() == SituacaoAssinatura.AGUARDANDO_PAGAMENTO;
        boolean podeCancelar = renovacao && a.getIdAssinaturaExterna() != null;
        return new AssinaturaResponse(true, atual.temAcesso(), a.getSituacao(), PlanoResponse.from(a.getPlano()),
                a.getValorMensal(), a.getDataContratacao(), a.getDataProximoVencimento(), a.getDataExpiracaoAcesso(),
                a.getDataCancelamento(), renovacao, podeCancelar, urlPendente);
    }

    public static AssinaturaResponse from(AssinaturaEntity assinatura, boolean temAcesso) {
        return from(new SituacaoAtual(assinatura, temAcesso, null));
    }
}
