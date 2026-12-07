-- Exemplo para um serviço sem histórico Envers existente. Não executado automaticamente.
CREATE TABLE IF NOT EXISTS revisao_auditoria (
    id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    instante BIGINT NOT NULL,
    usuario_id VARCHAR(255),
    ip VARCHAR(45)
) ENGINE=InnoDB;
