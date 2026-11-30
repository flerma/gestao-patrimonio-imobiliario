package com.techup.gestao_patrimonio_imobiliario.api.assinatura;

import java.math.BigDecimal;

import com.techup.gestao_patrimonio_imobiliario.data.assinatura.PlanoAssinaturaEntity;

/** limiteImoveis nulo = ilimitado. */
public record PlanoResponse(
        String codigo,
        String nome,
        String descricao,
        BigDecimal valorMensal,
        Integer limiteImoveis,
        boolean ilimitado) {

    public static PlanoResponse from(PlanoAssinaturaEntity plano) {
        if (plano == null) {
            return null;
        }
        return new PlanoResponse(plano.getCodigo(), plano.getNome(), plano.getDescricao(), plano.getValorMensal(),
                plano.getLimiteImoveis(), plano.getLimiteImoveis() == null);
    }
}
