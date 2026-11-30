package com.techup.gestao_patrimonio_imobiliario.core.assinatura;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoAssinatura;

/** Regras puras de periodo de acesso (sem dependencias, testaveis isoladamente). */
public final class RegrasVigencia {

    public static final ZoneId ZONA = ZoneId.of("America/Sao_Paulo");

    private RegrasVigencia() {
    }

    public static LocalDate hoje() {
        return LocalDate.now(ZONA);
    }

    public static LocalDateTime agora() {
        return LocalDateTime.now(ZONA);
    }

    /**
     * Acesso ao plano pago:
     * - ATIVA / EM_ATRASO: ate a data de expiracao + tolerancia (cobre a renovacao em processamento e o atraso);
     * - CANCELAMENTO_SOLICITADO: ate o fim do periodo ja pago, sem tolerancia;
     * - demais situacoes: sem acesso.
     */
    public static boolean temAcesso(SituacaoAssinatura situacao, LocalDate dataExpiracaoAcesso,
                                    LocalDate hoje, int diasTolerancia) {
        if (situacao == null || dataExpiracaoAcesso == null) {
            return false;
        }
        return switch (situacao) {
            case ATIVA, EM_ATRASO -> !hoje.isAfter(dataExpiracaoAcesso.plusDays(diasTolerancia));
            case CANCELAMENTO_SOLICITADO -> !hoje.isAfter(dataExpiracaoAcesso);
            default -> false;
        };
    }

    /**
     * Novo fim do periodo apos o pagamento da mensalidade com vencimento informado:
     * um mes a partir do vencimento pago, sem nunca reduzir um periodo ja liberado.
     */
    public static LocalDate novaExpiracao(LocalDate expiracaoAtual, LocalDate vencimentoPago) {
        LocalDate fim = vencimentoPago.plusMonths(1);
        return expiracaoAtual != null && expiracaoAtual.isAfter(fim) ? expiracaoAtual : fim;
    }
}
