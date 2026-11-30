package com.techup.gestao_patrimonio_imobiliario.api.assinatura;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoPagamentoAssinatura;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.PagamentoAssinaturaEntity;

public record PagamentoAssinaturaResponse(
        BigDecimal valor,
        SituacaoPagamentoAssinatura situacao,
        String formaPagamento,
        LocalDate dataVencimento,
        LocalDateTime dataPagamento) {

    public static PagamentoAssinaturaResponse from(PagamentoAssinaturaEntity p) {
        return new PagamentoAssinaturaResponse(p.getValor(), p.getSituacao(), p.getFormaPagamento(),
                p.getDataVencimento(), p.getDataPagamento());
    }
}
