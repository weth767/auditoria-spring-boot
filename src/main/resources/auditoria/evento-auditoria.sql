-- PostgreSQL example. Add to a service migration and adjust the table name.
CREATE TABLE IF NOT EXISTS audit_event (
    id UUID PRIMARY KEY,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    action VARCHAR(255) NOT NULL,
    feature VARCHAR(255),
    target_type VARCHAR(255),
    target_id VARCHAR(255),
    service VARCHAR(255),
    actor_id VARCHAR(255),
    ip VARCHAR(45),
    correlation_id VARCHAR(255),
    before_state TEXT,
    after_state TEXT,
    context TEXT
);
