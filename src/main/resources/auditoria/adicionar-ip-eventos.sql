-- Exemplo para uma tabela de eventos existente em PostgreSQL ou MySQL.
-- Substitua evento_auditoria pelo nome configurado; execute somente se a coluna não existir.
ALTER TABLE evento_auditoria ADD COLUMN ip VARCHAR(45);
