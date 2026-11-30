package com.techup.gestao_patrimonio_imobiliario.api.assinatura;

import com.techup.gestao_patrimonio_imobiliario.core.assinatura.AssinaturaService.Limites;

/** planoVigente nulo = sem plano pago. limiteImoveis nulo = ilimitado. */
public record LimitesPlanoResponse(
        PlanoResponse planoVigente,
        Integer limiteImoveis,
        long imoveisCadastrados,
        boolean podeCadastrarImovel) {

    public static LimitesPlanoResponse from(Limites limites) {
        return new LimitesPlanoResponse(PlanoResponse.from(limites.planoVigente()), limites.limiteImoveis(),
                limites.imoveisCadastrados(), limites.podeCadastrarImovel());
    }
}
