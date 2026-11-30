package com.techup.gestao_patrimonio_imobiliario.data.assinatura;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import com.techup.gestao_patrimonio_imobiliario.core.enums.ProvedorPagamento;
import com.techup.gestao_patrimonio_imobiliario.core.enums.SituacaoCheckout;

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

/** Cada tentativa de contratacao. O id local e enviado ao provedor como referencia externa. */
@Entity
@Table(name = "checkouts_assinatura")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CheckoutAssinaturaEntity {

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

    @Column(name = "id_checkout_externo", length = 100)
    private String idCheckoutExterno;

    @Column(name = "url_checkout", length = 500)
    private String urlCheckout;

    @Column(name = "valor", nullable = false, precision = 10, scale = 2)
    private BigDecimal valor;

    @Enumerated(EnumType.STRING)
    @Column(name = "situacao", nullable = false, length = 30)
    private SituacaoCheckout situacao;

    @Column(name = "id_cliente_externo", length = 100)
    private String idClienteExterno;

    @Column(name = "assinatura_id")
    private UUID assinaturaId;

    @Column(name = "data_criacao", nullable = false)
    private LocalDateTime dataCriacao;

    @Column(name = "data_expiracao", nullable = false)
    private LocalDateTime dataExpiracao;

    @Column(name = "data_atualizacao", nullable = false)
    private LocalDateTime dataAtualizacao;
}
