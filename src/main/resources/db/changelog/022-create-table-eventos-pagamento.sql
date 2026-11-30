--liquibase formatted sql

--changeset fernando:022-create-table-eventos-pagamento
-- Webhooks recebidos do provedor de pagamento: idempotencia (UNIQUE no id do
-- evento), auditoria e reprocessamento. conteudo guarda apenas campos
-- tecnicos (sanitizado): sem nome, documento, e-mail, telefone ou cartao.
CREATE TABLE eventos_pagamento (
    id UUID PRIMARY KEY,
    provedor_pagamento VARCHAR(30) NOT NULL,
    id_evento_externo VARCHAR(200) NOT NULL,
    tipo_evento VARCHAR(100) NOT NULL,
    conteudo JSONB NOT NULL,
    processado BOOLEAN NOT NULL DEFAULT FALSE,
    tentativas INTEGER NOT NULL DEFAULT 0,
    data_recebimento TIMESTAMP NOT NULL,
    data_processamento TIMESTAMP,
    mensagem_erro TEXT,
    CONSTRAINT uk_eventos_pagamento_externo UNIQUE (provedor_pagamento, id_evento_externo)
);
CREATE INDEX idx_eventos_pagamento_pendentes ON eventos_pagamento (data_recebimento) WHERE processado = FALSE;
--rollback DROP TABLE eventos_pagamento;
