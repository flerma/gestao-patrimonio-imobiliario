package com.techup.gestao_patrimonio_imobiliario.api.assinatura;

import java.time.LocalDateTime;
import java.util.UUID;

import com.techup.gestao_patrimonio_imobiliario.core.assinatura.ContratacaoAssinaturaService.ContratacaoIniciada;

/** O frontend deve redirecionar o navegador para urlCheckout (pagina hospedada do provedor). */
public record ContratacaoResponse(UUID idContratacao, String urlCheckout, LocalDateTime dataExpiracao) {

    public static ContratacaoResponse from(ContratacaoIniciada c) {
        return new ContratacaoResponse(c.idContratacao(), c.urlCheckout(), c.dataExpiracao());
    }
}
