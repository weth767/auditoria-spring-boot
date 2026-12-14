-- Example for an existing PostgreSQL or MySQL event table.
-- Replace audit_event with the configured table name; run only if the column is absent.
ALTER TABLE audit_event ADD COLUMN ip VARCHAR(45);
