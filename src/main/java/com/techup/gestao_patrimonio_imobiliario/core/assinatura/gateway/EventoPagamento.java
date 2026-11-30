package com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Evento normalizado. Campos nao aplicaveis ao tipo ficam nulos.
 *
 * @param referenciaExterna referencia enviada na criacao (id local do checkout), quando o provedor a devolve
 */
public record EventoPagamento(
        TipoEventoPagamento tipo,
        String idCheckoutExterno,
        String idClienteExterno,
        String idAssinaturaExterna,
        String referenciaExterna,
        String idPagamentoExterno,
        BigDecimal valor,
        LocalDate dataVencimento,
        LocalDateTime dataPagamento,
        LocalDate proximoVencimento,
        String formaPagamento) {

    public static EventoPagamento ignorado() {
        return new EventoPagamento(TipoEventoPagamento.IGNORADO, null, null, null, null, null, null, null, null, null, null);
    }
}
