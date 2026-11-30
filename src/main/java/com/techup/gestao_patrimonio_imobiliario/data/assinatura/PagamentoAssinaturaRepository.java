package com.techup.gestao_patrimonio_imobiliario.data.assinatura;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.techup.gestao_patrimonio_imobiliario.core.enums.ProvedorPagamento;

public interface PagamentoAssinaturaRepository extends JpaRepository<PagamentoAssinaturaEntity, UUID> {

    Optional<PagamentoAssinaturaEntity> findByProvedorPagamentoAndIdPagamentoExterno(
            ProvedorPagamento provedor, String idPagamentoExterno);

    @Query("""
            select p from PagamentoAssinaturaEntity p
            where p.assinaturaId in (select a.id from AssinaturaEntity a where a.usuarioId = :usuarioId)
            order by p.dataVencimento desc
            """)
    List<PagamentoAssinaturaEntity> findAllDoUsuario(@Param("usuarioId") UUID usuarioId);
}
