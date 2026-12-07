-- Exemplo para PostgreSQL. Inclua em uma migration do serviço e ajuste o nome da tabela.
CREATE TABLE IF NOT EXISTS evento_auditoria (
    id UUID PRIMARY KEY,
    ocorrido_em TIMESTAMP WITH TIME ZONE NOT NULL,
    acao VARCHAR(255) NOT NULL,
    funcionalidade VARCHAR(255),
    alvo_tipo VARCHAR(255),
    alvo_id VARCHAR(255),
    servico VARCHAR(255),
    ator_id VARCHAR(255),
    ip VARCHAR(45),
    correlacao_id VARCHAR(255),
    estado_anterior TEXT,
    estado_posterior TEXT,
    contexto TEXT
);
