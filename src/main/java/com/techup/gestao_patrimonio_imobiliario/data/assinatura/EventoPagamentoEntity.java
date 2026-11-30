package com.techup.gestao_patrimonio_imobiliario.data.assinatura;

import java.time.LocalDateTime;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.techup.gestao_patrimonio_imobiliario.core.enums.ProvedorPagamento;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Webhook recebido do provedor de pagamento (idempotencia, auditoria e reprocessamento). */
@Entity
@Table(name = "eventos_pagamento")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EventoPagamentoEntity {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "provedor_pagamento", nullable = false, length = 30)
    private ProvedorPagamento provedorPagamento;

    @Column(name = "id_evento_externo", nullable = false, length = 200)
    private String idEventoExterno;

    @Column(name = "tipo_evento", nullable = false, length = 100)
    private String tipoEvento;

    /** JSON ja sanitizado pelo adaptador do provedor. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "conteudo", nullable = false, columnDefinition = "jsonb")
    private String conteudo;

    @Column(name = "processado", nullable = false)
    private boolean processado;

    @Column(name = "tentativas", nullable = false)
    private int tentativas;

    @Column(name = "data_recebimento", nullable = false)
    private LocalDateTime dataRecebimento;

    @Column(name = "data_processamento")
    private LocalDateTime dataProcessamento;

    @Column(name = "mensagem_erro", columnDefinition = "text")
    private String mensagemErro;
}
