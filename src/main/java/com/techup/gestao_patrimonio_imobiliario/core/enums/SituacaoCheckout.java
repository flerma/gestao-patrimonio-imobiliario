package com.techup.gestao_patrimonio_imobiliario.core.enums;

public enum SituacaoCheckout {
    CRIADO,
    PAGO,
    EXPIRADO,
    CANCELADO,
    /** A chamada ao provedor terminou sem resposta conclusiva (ex.: timeout). Conciliada pelo webhook ou expira. */
    INCERTO,
    /** O provedor recusou a criacao. */
    FALHOU
}
