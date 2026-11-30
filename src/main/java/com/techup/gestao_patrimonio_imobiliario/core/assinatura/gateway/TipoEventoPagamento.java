package com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway;

/** Eventos de pagamento em linguagem de dominio, independentes do provedor. */
public enum TipoEventoPagamento {
    CHECKOUT_PAGO,
    CHECKOUT_EXPIRADO,
    CHECKOUT_CANCELADO,
    ASSINATURA_CRIADA,
    /** Recorrencia encerrada no provedor (removida ou inativada). */
    ASSINATURA_REMOVIDA,
    PAGAMENTO_CRIADO,
    PAGAMENTO_CONFIRMADO,
    PAGAMENTO_RECEBIDO,
    PAGAMENTO_ATRASADO,
    PAGAMENTO_ESTORNADO,
    PAGAMENTO_REMOVIDO,
    /** Evento sem efeito no dominio: registrado para auditoria e marcado como processado. */
    IGNORADO
}
