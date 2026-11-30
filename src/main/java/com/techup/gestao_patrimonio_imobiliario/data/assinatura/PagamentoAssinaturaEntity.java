package com.techup.gestao_patrimonio_imobiliario.data.assinatura;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import com.techup.gestao_patrimonio_imobiliario.core.enums.ProvedorPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoPagamentoAssinatura;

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

@Entity
@Table(name = "pagamentos_assinatura")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PagamentoAssinaturaEntity {

    @Id
    private UUID id;

    @Column(name = "assinatura_id", nullable = false)
    private UUID assinaturaId;

    @Enumerated(EnumType.STRING)
    @Column(name = "provedor_pagamento", nullable = false, length = 30)
    private ProvedorPagamento provedorPagamento;

    @Column(name = "id_pagamento_externo", nullable = false, length = 100)
    private String idPagamentoExterno;

    @Column(name = "valor", nullable = false, precision = 10, scale = 2)
    private BigDecimal valor;

    @Enumerated(EnumType.STRING)
    @Column(name = "situacao", nullable = false, length = 40)
    private SituacaoPagamentoAssinatura situacao;

    @Column(name = "forma_pagamento", length = 40)
    private String formaPagamento;

    @Column(name = "data_vencimento", nullable = false)
    private LocalDate dataVencimento;

    @Column(name = "data_pagamento")
    private LocalDateTime dataPagamento;

    /** true depois que este pagamento estendeu o periodo de acesso (evita estender duas vezes). */
    @Column(name = "periodo_liberado", nullable = false)
    private boolean periodoLiberado;

    @Column(name = "data_criacao", nullable = false)
    private LocalDateTime dataCriacao;

    @Column(name = "data_atualizacao", nullable = false)
    private LocalDateTime dataAtualizacao;
}
