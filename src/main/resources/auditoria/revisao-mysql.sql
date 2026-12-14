-- Example for a service without existing Envers history. Not executed automatically.
CREATE TABLE IF NOT EXISTS audit_revision (
    id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    revision_timestamp BIGINT NOT NULL,
    user_id VARCHAR(255),
    ip VARCHAR(45)
) ENGINE=InnoDB;
