package com.techup.gestao_patrimonio_imobiliario.data.assinatura;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface EventoPagamentoRepository extends JpaRepository<EventoPagamentoEntity, UUID> {

    /**
     * Insercao idempotente: retorna 0 quando o provedor reenvia um evento ja
     * registrado (mesmo id), sem lancar excecao nem abortar a transacao.
     */
    @Modifying
    @Query(value = """
            INSERT INTO eventos_pagamento
                (id, provedor_pagamento, id_evento_externo, tipo_evento, conteudo, processado, tentativas, data_recebimento)
            VALUES (:id, :provedor, :idEvento, :tipo, CAST(:conteudo AS jsonb), FALSE, 0, :dataRecebimento)
            ON CONFLICT (provedor_pagamento, id_evento_externo) DO NOTHING
            """, nativeQuery = true)
    int inserirSeNovo(@Param("id") UUID id,
                      @Param("provedor") String provedor,
                      @Param("idEvento") String idEvento,
                      @Param("tipo") String tipo,
                      @Param("conteudo") String conteudo,
                      @Param("dataRecebimento") LocalDateTime dataRecebimento);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from EventoPagamentoEntity e where e.id = :id")
    Optional<EventoPagamentoEntity> findComBloqueioById(@Param("id") UUID id);

    @Query("""
            select e.id from EventoPagamentoEntity e
            where e.processado = false and e.tentativas < :maxTentativas
            order by e.dataRecebimento
            """)
    List<UUID> findIdsPendentes(@Param("maxTentativas") int maxTentativas, Limit limite);
}
