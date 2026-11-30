--liquibase formatted sql

--changeset fernando:020-create-table-checkouts-assinatura
-- Cada tentativa de contratacao. O id local e enviado ao provedor como
-- referencia externa (externalReference no Asaas).
CREATE TABLE checkouts_assinatura (
    id UUID PRIMARY KEY,
    usuario_id UUID NOT NULL REFERENCES usuarios(id),
    plano_id UUID NOT NULL REFERENCES planos_assinatura(id),
    provedor_pagamento VARCHAR(30) NOT NULL,
    id_checkout_externo VARCHAR(100),
    url_checkout VARCHAR(500),
    valor NUMERIC(10,2) NOT NULL,
    situacao VARCHAR(30) NOT NULL,
    id_cliente_externo VARCHAR(100),
    assinatura_id UUID REFERENCES assinaturas(id),
    data_criacao TIMESTAMP NOT NULL,
    data_expiracao TIMESTAMP NOT NULL,
    data_atualizacao TIMESTAMP NOT NULL,
    CONSTRAINT uk_checkouts_assinatura_externo UNIQUE (provedor_pagamento, id_checkout_externo)
);
CREATE INDEX idx_checkouts_assinatura_usuario ON checkouts_assinatura (usuario_id);
--rollback DROP TABLE checkouts_assinatura;
