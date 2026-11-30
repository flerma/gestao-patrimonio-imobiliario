package com.techup.gestao_patrimonio_imobiliario.core.enums;

import java.util.EnumSet;
import java.util.Set;

public enum SituacaoAssinatura {
    /** Checkout pago; aguardando a confirmacao financeira da primeira mensalidade. */
    AGUARDANDO_PAGAMENTO,
    /** Mensalidade em dia: acesso liberado ate data_expiracao_acesso. */
    ATIVA,
    /** Mensalidade vencida: acesso mantido durante o periodo de tolerancia. */
    EM_ATRASO,
    /** Renovacao interrompida: acesso mantido ate o fim do periodo ja pago. */
    CANCELAMENTO_SOLICITADO,
    /** Periodo encerrado (expirado ou cancelado): usuario sem plano pago. */
    ENCERRADA,
    /** Pagamento estornado: acesso encerrado. */
    ESTORNADA;

    /** Situacoes "abertas" - no maximo uma por usuario (indice unico parcial no banco). */
    public static final Set<SituacaoAssinatura> ABERTAS =
            EnumSet.of(AGUARDANDO_PAGAMENTO, ATIVA, EM_ATRASO, CANCELAMENTO_SOLICITADO);

    public boolean aberta() {
        return ABERTAS.contains(this);
    }
}
