package com.techup.gestao_patrimonio_imobiliario.data.assinatura;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import com.techup.gestao_patrimonio_imobiliario.core.enums.ProvedorPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoAssinatura;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "assinaturas")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssinaturaEntity {

    @Id
    private UUID id;

    @Column(name = "usuario_id", nullable = false)
    private UUID usuarioId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "plano_id", nullable = false)
    private PlanoAssinaturaEntity plano;

    @Enumerated(EnumType.STRING)
    @Column(name = "provedor_pagamento", nullable = false, length = 30)
    private ProvedorPagamento provedorPagamento;

    @Column(name = "id_cliente_externo", length = 100)
    private String idClienteExterno;

    @Column(name = "id_assinatura_externa", length = 100)
    private String idAssinaturaExterna;

    @Column(name = "valor_mensal", nullable = false, precision = 10, scale = 2)
    private BigDecimal valorMensal;

    @Enumerated(EnumType.STRING)
    @Column(name = "situacao", nullable = false, length = 40)
    private SituacaoAssinatura situacao;

    @Column(name = "data_contratacao", nullable = false)
    private LocalDateTime dataContratacao;

    @Column(name = "data_proximo_vencimento")
    private LocalDate dataProximoVencimento;

    @Column(name = "data_expiracao_acesso")
    private LocalDate dataExpiracaoAcesso;

    @Column(name = "data_cancelamento")
    private LocalDateTime dataCancelamento;

    @Column(name = "data_atualizacao", nullable = false)
    private LocalDateTime dataAtualizacao;
}
