package com.techup.gestao_patrimonio_imobiliario.data.assinatura;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.techup.gestao_patrimonio_imobiliario.core.enums.ProvedorPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoCheckout;

public interface CheckoutAssinaturaRepository extends JpaRepository<CheckoutAssinaturaEntity, UUID> {

    Optional<CheckoutAssinaturaEntity> findByProvedorPagamentoAndIdCheckoutExterno(
            ProvedorPagamento provedor, String idCheckoutExterno);

    Optional<CheckoutAssinaturaEntity> findFirstByUsuarioIdAndSituacaoAndDataExpiracaoAfterOrderByDataCriacaoDesc(
            UUID usuarioId, SituacaoCheckout situacao, LocalDateTime agora);

    List<CheckoutAssinaturaEntity> findAllBySituacaoInAndDataExpiracaoBefore(
            Collection<SituacaoCheckout> situacoes, LocalDateTime limite);
}
