package com.techup.gestao_patrimonio_imobiliario.core.assinatura;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoAssinatura;

class RegrasVigenciaTest {

    private static final LocalDate EXPIRACAO = LocalDate.of(2026, 12, 30);

    @Test
    void ativaTemAcessoAteExpiracaoMaisTolerancia() {
        assertTrue(RegrasVigencia.temAcesso(SituacaoAssinatura.ATIVA, EXPIRACAO, EXPIRACAO.plusDays(5), 5));
        assertFalse(RegrasVigencia.temAcesso(SituacaoAssinatura.ATIVA, EXPIRACAO, EXPIRACAO.plusDays(6), 5));
    }

    @Test
    void emAtrasoMantemAcessoDuranteTolerancia() {
        assertTrue(RegrasVigencia.temAcesso(SituacaoAssinatura.EM_ATRASO, EXPIRACAO, EXPIRACAO.plusDays(3), 5));
        assertFalse(RegrasVigencia.temAcesso(SituacaoAssinatura.EM_ATRASO, EXPIRACAO, EXPIRACAO.plusDays(6), 5));
    }

    @Test
    void canceladaMantemAcessoSomenteAteOFimDoPeriodoPago() {
        assertTrue(RegrasVigencia.temAcesso(SituacaoAssinatura.CANCELAMENTO_SOLICITADO, EXPIRACAO, EXPIRACAO, 5));
        assertFalse(RegrasVigencia.temAcesso(SituacaoAssinatura.CANCELAMENTO_SOLICITADO, EXPIRACAO, EXPIRACAO.plusDays(1), 5));
    }

    @Test
    void demaisSituacoesNaoTemAcesso() {
        for (SituacaoAssinatura s : new SituacaoAssinatura[] {
                SituacaoAssinatura.AGUARDANDO_PAGAMENTO, SituacaoAssinatura.ENCERRADA, SituacaoAssinatura.ESTORNADA}) {
            assertFalse(RegrasVigencia.temAcesso(s, EXPIRACAO, EXPIRACAO.minusDays(10), 5), s.name());
        }
        assertFalse(RegrasVigencia.temAcesso(SituacaoAssinatura.ATIVA, null, EXPIRACAO, 5));
    }

    @Test
    void novaExpiracaoEUmMesAposOVencimentoPagoSemReduzirPeriodo() {
        assertEquals(LocalDate.of(2026, 12, 30), RegrasVigencia.novaExpiracao(null, LocalDate.of(2026, 11, 30)));
        assertEquals(LocalDate.of(2027, 1, 30),
                RegrasVigencia.novaExpiracao(LocalDate.of(2026, 12, 30), LocalDate.of(2026, 12, 30)));
        // pagamento antigo reprocessado nao reduz o periodo ja liberado
        assertEquals(LocalDate.of(2027, 1, 30),
                RegrasVigencia.novaExpiracao(LocalDate.of(2027, 1, 30), LocalDate.of(2026, 11, 30)));
        // fim de mes: 31/01 + 1 mes = 28/02
        assertEquals(LocalDate.of(2027, 2, 28), RegrasVigencia.novaExpiracao(null, LocalDate.of(2027, 1, 31)));
    }
}
