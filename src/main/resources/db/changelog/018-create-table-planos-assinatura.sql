--liquibase formatted sql

--changeset fernando:018-create-table-planos-assinatura
-- Planos comercializados. O backend controla planos, permissoes e periodo de
-- acesso; o provedor de pagamento (Asaas) so processa a cobranca recorrente.
-- limite_imoveis NULL = ilimitado.
CREATE TABLE planos_assinatura (
    id UUID PRIMARY KEY,
    codigo VARCHAR(40) NOT NULL,
    nome VARCHAR(100) NOT NULL,
    descricao VARCHAR(500),
    valor_mensal NUMERIC(10,2) NOT NULL,
    limite_imoveis INTEGER,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_planos_assinatura_codigo UNIQUE (codigo)
);

INSERT INTO planos_assinatura (id, codigo, nome, descricao, valor_mensal, limite_imoveis, ativo)
VALUES (
    '5f1c7a8e-3b2d-4c61-9a0e-7d4b2f6c1a01',
    'PROFISSIONAL',
    'Profissional',
    'Acesso ilimitado: imoveis, inquilinos, contratos, pagamentos e alertas sem limite.',
    29.90,
    NULL,
    TRUE
);
--rollback DROP TABLE planos_assinatura;
