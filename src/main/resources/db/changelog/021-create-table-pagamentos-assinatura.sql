--liquibase formatted sql

--changeset fernando:021-create-table-pagamentos-assinatura
-- Mensalidades da assinatura. periodo_liberado garante que o mesmo pagamento
-- (ex.: PAYMENT_CONFIRMED seguido de PAYMENT_RECEIVED) estenda o acesso uma unica vez.
CREATE TABLE pagamentos_assinatura (
    id UUID PRIMARY KEY,
    assinatura_id UUID NOT NULL REFERENCES assinaturas(id),
    provedor_pagamento VARCHAR(30) NOT NULL,
    id_pagamento_externo VARCHAR(100) NOT NULL,
    valor NUMERIC(10,2) NOT NULL,
    situacao VARCHAR(40) NOT NULL,
    forma_pagamento VARCHAR(40),
    data_vencimento DATE NOT NULL,
    data_pagamento TIMESTAMP,
    periodo_liberado BOOLEAN NOT NULL DEFAULT FALSE,
    data_criacao TIMESTAMP NOT NULL,
    data_atualizacao TIMESTAMP NOT NULL,
    CONSTRAINT uk_pagamentos_assinatura_externo UNIQUE (provedor_pagamento, id_pagamento_externo)
);
CREATE INDEX idx_pagamentos_assinatura_assinatura ON pagamentos_assinatura (assinatura_id);
--rollback DROP TABLE pagamentos_assinatura;
