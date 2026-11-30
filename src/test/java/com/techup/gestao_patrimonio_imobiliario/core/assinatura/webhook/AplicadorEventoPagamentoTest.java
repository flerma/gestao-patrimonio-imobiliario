package com.techup.gestao_patrimonio_imobiliario.core.assinatura.webhook;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.EventoPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway.TipoEventoPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.enums.ProvedorPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoAssinatura;
import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoCheckout;
import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoPagamentoAssinatura;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.AssinaturaEntity;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.AssinaturaRepository;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.CheckoutAssinaturaEntity;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.CheckoutAssinaturaRepository;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.PagamentoAssinaturaEntity;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.PagamentoAssinaturaRepository;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.PlanoAssinaturaEntity;

class AplicadorEventoPagamentoTest {

    private static final ProvedorPagamento ASAAS = ProvedorPagamento.ASAAS;
    private static final LocalDate VENCIMENTO = LocalDate.of(2026, 11, 30);

    private AssinaturaRepository assinaturas;
    private CheckoutAssinaturaRepository checkouts;
    private PagamentoAssinaturaRepository pagamentos;
    private AplicadorEventoPagamento aplicador;

    /** "Banco" em memoria para os pagamentos. */
    private final Map<String, PagamentoAssinaturaEntity> pagamentosSalvos = new HashMap<>();

    @BeforeEach
    void configurar() {
        assinaturas = mock(AssinaturaRepository.class);
        checkouts = mock(CheckoutAssinaturaRepository.class);
        pagamentos = mock(PagamentoAssinaturaRepository.class);
        aplicador = new AplicadorEventoPagamento(assinaturas, checkouts, pagamentos);

        when(pagamentos.findByProvedorPagamentoAndIdPagamentoExterno(eq(ASAAS), any()))
                .thenAnswer(inv -> Optional.ofNullable(pagamentosSalvos.get(inv.<String>getArgument(1))));
        when(pagamentos.save(any())).thenAnswer(inv -> {
            PagamentoAssinaturaEntity p = inv.getArgument(0);
            pagamentosSalvos.put(p.getIdPagamentoExterno(), p);
            return p;
        });
        when(assinaturas.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private AssinaturaEntity assinaturaVinculada(SituacaoAssinatura situacao) {
        AssinaturaEntity a = AssinaturaEntity.builder()
                .id(UUID.randomUUID()).usuarioId(UUID.randomUUID())
                .provedorPagamento(ASAAS).idAssinaturaExterna("sub_1").idClienteExterno("cus_1")
                .valorMensal(new BigDecimal("29.90")).situacao(situacao)
                .dataContratacao(LocalDateTime.now()).dataAtualizacao(LocalDateTime.now())
                .build();
        when(assinaturas.findByProvedorPagamentoAndIdAssinaturaExterna(ASAAS, "sub_1")).thenReturn(Optional.of(a));
        when(assinaturas.findComBloqueioById(a.getId())).thenReturn(Optional.of(a));
        return a;
    }

    private static EventoPagamento pagamento(TipoEventoPagamento tipo, String idPagamento, LocalDate vencimento) {
        return new EventoPagamento(tipo, null, "cus_1", "sub_1", null, idPagamento, new BigDecimal("29.90"),
                vencimento, vencimento.atStartOfDay(), null, "CREDIT_CARD");
    }

    @Test
    void confirmadoERecebidoDoMesmoPagamentoLiberamOPeriodoUmaUnicaVez() {
        AssinaturaEntity a = assinaturaVinculada(SituacaoAssinatura.AGUARDANDO_PAGAMENTO);

        aplicador.aplicar(ASAAS, pagamento(TipoEventoPagamento.PAGAMENTO_CONFIRMADO, "pay_1", VENCIMENTO));
        aplicador.aplicar(ASAAS, pagamento(TipoEventoPagamento.PAGAMENTO_RECEBIDO, "pay_1", VENCIMENTO));
        aplicador.aplicar(ASAAS, pagamento(TipoEventoPagamento.PAGAMENTO_CONFIRMADO, "pay_1", VENCIMENTO));

        assertEquals(SituacaoAssinatura.ATIVA, a.getSituacao());
        assertEquals(VENCIMENTO.plusMonths(1), a.getDataExpiracaoAcesso());
        assertEquals(SituacaoPagamentoAssinatura.RECEBIDO, pagamentosSalvos.get("pay_1").getSituacao());
    }

    @Test
    void renovacaoMensalEstendeAPartirDoVencimentoPago() {
        AssinaturaEntity a = assinaturaVinculada(SituacaoAssinatura.AGUARDANDO_PAGAMENTO);

        aplicador.aplicar(ASAAS, pagamento(TipoEventoPagamento.PAGAMENTO_CONFIRMADO, "pay_1", VENCIMENTO));
        aplicador.aplicar(ASAAS, pagamento(TipoEventoPagamento.PAGAMENTO_ATRASADO, "pay_2", VENCIMENTO.plusMonths(1)));
        assertEquals(SituacaoAssinatura.EM_ATRASO, a.getSituacao());

        aplicador.aplicar(ASAAS, pagamento(TipoEventoPagamento.PAGAMENTO_CONFIRMADO, "pay_2", VENCIMENTO.plusMonths(1)));
        assertEquals(SituacaoAssinatura.ATIVA, a.getSituacao());
        assertEquals(VENCIMENTO.plusMonths(2), a.getDataExpiracaoAcesso());
    }

    @Test
    void atrasoDepoisDaConfirmacaoNaoRebaixaPagamento() {
        AssinaturaEntity a = assinaturaVinculada(SituacaoAssinatura.AGUARDANDO_PAGAMENTO);
        aplicador.aplicar(ASAAS, pagamento(TipoEventoPagamento.PAGAMENTO_CONFIRMADO, "pay_1", VENCIMENTO));
        aplicador.aplicar(ASAAS, pagamento(TipoEventoPagamento.PAGAMENTO_ATRASADO, "pay_1", VENCIMENTO));

        assertEquals(SituacaoAssinatura.ATIVA, a.getSituacao());
        assertEquals(SituacaoPagamentoAssinatura.CONFIRMADO, pagamentosSalvos.get("pay_1").getSituacao());
    }

    @Test
    void estornoEncerraOAcesso() {
        AssinaturaEntity a = assinaturaVinculada(SituacaoAssinatura.AGUARDANDO_PAGAMENTO);
        aplicador.aplicar(ASAAS, pagamento(TipoEventoPagamento.PAGAMENTO_CONFIRMADO, "pay_1", VENCIMENTO));
        aplicador.aplicar(ASAAS, pagamento(TipoEventoPagamento.PAGAMENTO_ESTORNADO, "pay_1", VENCIMENTO));

        assertEquals(SituacaoAssinatura.ESTORNADA, a.getSituacao());
        assertEquals(SituacaoPagamentoAssinatura.ESTORNADO, pagamentosSalvos.get("pay_1").getSituacao());
    }

    @Test
    void pagamentoAntesDaAssinaturaVinculadaFicaPendente() {
        when(assinaturas.findByProvedorPagamentoAndIdAssinaturaExterna(ASAAS, "sub_1")).thenReturn(Optional.empty());
        assertThrows(EventoPendenteException.class, () -> aplicador.aplicar(ASAAS,
                pagamento(TipoEventoPagamento.PAGAMENTO_CONFIRMADO, "pay_1", VENCIMENTO)));
    }

    @Test
    void cobrancaAvulsaSemAssinaturaEIgnorada() {
        aplicador.aplicar(ASAAS, new EventoPagamento(TipoEventoPagamento.PAGAMENTO_CONFIRMADO, null, "cus_1", null,
                null, "pay_9", BigDecimal.TEN, VENCIMENTO, null, null, null));
        verify(pagamentos, never()).save(any());
    }

    @Test
    void checkoutPagoCriaAssinaturaAguardandoPagamentoEEIdempotente() {
        UUID usuario = UUID.randomUUID();
        CheckoutAssinaturaEntity checkout = CheckoutAssinaturaEntity.builder()
                .id(UUID.randomUUID()).usuarioId(usuario).provedorPagamento(ASAAS)
                .plano(PlanoAssinaturaEntity.builder().id(UUID.randomUUID()).codigo("PROFISSIONAL").build())
                .idCheckoutExterno("chk_1").valor(new BigDecimal("29.90")).situacao(SituacaoCheckout.CRIADO)
                .build();
        when(checkouts.findByProvedorPagamentoAndIdCheckoutExterno(ASAAS, "chk_1")).thenReturn(Optional.of(checkout));
        when(assinaturas.findFirstByUsuarioIdAndSituacaoInOrderByDataContratacaoDesc(eq(usuario), anyCollection()))
                .thenReturn(Optional.empty());

        EventoPagamento pago = new EventoPagamento(TipoEventoPagamento.CHECKOUT_PAGO, "chk_1", "cus_1", null, null,
                null, null, null, null, null, null);
        aplicador.aplicar(ASAAS, pago);
        aplicador.aplicar(ASAAS, pago);

        assertEquals(SituacaoCheckout.PAGO, checkout.getSituacao());
        assertEquals("cus_1", checkout.getIdClienteExterno());
        verify(assinaturas, org.mockito.Mockito.times(1)).save(any());
    }

    @Test
    void assinaturaCriadaVinculaPorClienteQuandoNaoHaReferencia() {
        AssinaturaEntity aguardando = AssinaturaEntity.builder()
                .id(UUID.randomUUID()).provedorPagamento(ASAAS).idClienteExterno("cus_1")
                .situacao(SituacaoAssinatura.AGUARDANDO_PAGAMENTO).build();
        when(assinaturas.findByProvedorPagamentoAndIdAssinaturaExterna(ASAAS, "sub_1")).thenReturn(Optional.empty());
        when(assinaturas.findFirstByProvedorPagamentoAndIdClienteExternoAndIdAssinaturaExternaIsNullAndSituacaoOrderByDataContratacaoDesc(
                ASAAS, "cus_1", SituacaoAssinatura.AGUARDANDO_PAGAMENTO)).thenReturn(Optional.of(aguardando));

        aplicador.aplicar(ASAAS, new EventoPagamento(TipoEventoPagamento.ASSINATURA_CRIADA, null, "cus_1", "sub_1",
                null, null, null, null, null, LocalDate.of(2026, 12, 30), null));

        assertEquals("sub_1", aguardando.getIdAssinaturaExterna());
        assertEquals(LocalDate.of(2026, 12, 30), aguardando.getDataProximoVencimento());
        assertNull(aguardando.getDataExpiracaoAcesso()); // acesso so com pagamento confirmado
    }

    @Test
    void remocaoDaRecorrenciaMantemAcessoAteOFimDoPeriodo() {
        AssinaturaEntity a = assinaturaVinculada(SituacaoAssinatura.ATIVA);
        a.setDataExpiracaoAcesso(VENCIMENTO.plusMonths(1));

        aplicador.aplicar(ASAAS, new EventoPagamento(TipoEventoPagamento.ASSINATURA_REMOVIDA, null, "cus_1", "sub_1",
                null, null, null, null, null, null, null));

        assertEquals(SituacaoAssinatura.CANCELAMENTO_SOLICITADO, a.getSituacao());
        assertEquals(VENCIMENTO.plusMonths(1), a.getDataExpiracaoAcesso());
    }
}
