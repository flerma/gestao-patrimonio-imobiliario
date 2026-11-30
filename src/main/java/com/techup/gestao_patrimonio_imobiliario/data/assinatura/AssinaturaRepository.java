package com.techup.gestao_patrimonio_imobiliario.data.assinatura;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.techup.gestao_patrimonio_imobiliario.core.enums.ProvedorPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoAssinatura;

import jakarta.persistence.LockModeType;

public interface AssinaturaRepository extends JpaRepository<AssinaturaEntity, UUID> {

    Optional<AssinaturaEntity> findFirstByUsuarioIdAndSituacaoInOrderByDataContratacaoDesc(
            UUID usuarioId, Collection<SituacaoAssinatura> situacoes);

    Optional<AssinaturaEntity> findFirstByUsuarioIdOrderByDataContratacaoDesc(UUID usuarioId);

    Optional<AssinaturaEntity> findByProvedorPagamentoAndIdAssinaturaExterna(
            ProvedorPagamento provedor, String idAssinaturaExterna);

    /** Assinatura criada pelo checkout pago e ainda nao vinculada a assinatura externa. */
    Optional<AssinaturaEntity> findFirstByProvedorPagamentoAndIdClienteExternoAndIdAssinaturaExternaIsNullAndSituacaoOrderByDataContratacaoDesc(
            ProvedorPagamento provedor, String idClienteExterno, SituacaoAssinatura situacao);

    List<AssinaturaEntity> findAllBySituacaoIn(Collection<SituacaoAssinatura> situacoes);

    /** Serializa atualizacoes concorrentes da mesma assinatura (ex.: dois eventos do mesmo pagamento). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AssinaturaEntity a where a.id = :id")
    Optional<AssinaturaEntity> findComBloqueioById(@Param("id") UUID id);
}
