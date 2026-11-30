--liquibase formatted sql

--changeset fernando:019-create-table-assinaturas
-- Assinatura do usuario. Colunas *_externo/_externa guardam os identificadores
-- do provedor de pagamento indicado em provedor_pagamento (hoje: ASAAS), para
-- que outro provedor possa ser adotado sem alterar o modelo.
CREATE TABLE assinaturas (
    id UUID PRIMARY KEY,
    usuario_id UUID NOT NULL REFERENCES usuarios(id),
    plano_id UUID NOT NULL REFERENCES planos_assinatura(id),
    provedor_pagamento VARCHAR(30) NOT NULL,
    id_cliente_externo VARCHAR(100),
    id_assinatura_externa VARCHAR(100),
    valor_mensal NUMERIC(10,2) NOT NULL,
    situacao VARCHAR(40) NOT NULL,
    data_contratacao TIMESTAMP NOT NULL,
    data_proximo_vencimento DATE,
    data_expiracao_acesso DATE,
    data_cancelamento TIMESTAMP,
    data_atualizacao TIMESTAMP NOT NULL,
    CONSTRAINT uk_assinaturas_externa UNIQUE (provedor_pagamento, id_assinatura_externa)
);
CREATE INDEX idx_assinaturas_usuario ON assinaturas (usuario_id);
CREATE INDEX idx_assinaturas_cliente_externo ON assinaturas (provedor_pagamento, id_cliente_externo);
-- No maximo uma assinatura "aberta" por usuario.
CREATE UNIQUE INDEX uk_assinaturas_usuario_aberta ON assinaturas (usuario_id)
    WHERE situacao IN ('AGUARDANDO_PAGAMENTO', 'ATIVA', 'EM_ATRASO', 'CANCELAMENTO_SOLICITADO');
--rollback DROP TABLE assinaturas;
