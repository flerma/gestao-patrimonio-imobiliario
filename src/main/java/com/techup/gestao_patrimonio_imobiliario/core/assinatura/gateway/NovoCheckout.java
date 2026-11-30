package com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Dados neutros para criar um checkout recorrente mensal.
 *
 * @param referencia id local da contratacao (checkouts_assinatura.id), enviado como referencia externa
 * @param primeiroVencimento data da primeira cobranca, calculada pelo backend
 */
public record NovoCheckout(
        UUID referencia,
        String nomeItem,
        String descricaoItem,
        BigDecimal valorMensal,
        LocalDate primeiroVencimento,
        int minutosExpiracao) {
}
