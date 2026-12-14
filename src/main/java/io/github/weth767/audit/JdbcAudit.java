package io.github.weth767.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Persists events in the business operation's JDBC transaction. */
public class JdbcAudit implements Audit {
    private static final Logger LOG = LoggerFactory.getLogger(JdbcAudit.class);
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final String table;
    private final AuditProperties.Database database;
    private final AuditContextProvider provider;

    public JdbcAudit(JdbcTemplate jdbc, ObjectMapper json, AuditProperties configuration) {
        this(jdbc, json, configuration, null);
    }

    public JdbcAudit(JdbcTemplate jdbc, ObjectMapper json, AuditProperties configuration,
                         AuditContextProvider provider) {
        this.jdbc = jdbc;
        this.json = json;
        this.table = configuration.validatedTableName();
        this.database = Objects.requireNonNull(configuration.getDatabase(), "Audit database is required");
        this.provider = provider;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(AuditEvent event) {
        Objects.requireNonNull(event, "Event is required");
        Objects.requireNonNull(event.id(), "ID is required");
        Objects.requireNonNull(event.occurredAt(), "Timestamp is required");
        if (event.action() == null || event.action().isBlank()) {
            throw new IllegalArgumentException("Action is required");
        }
        AuditContext current = provider == null || (event.actorId() != null && event.ip() != null)
                ? null : provider.getContext();
        String actor = event.actorId() != null ? event.actorId() : current == null ? null : current.userId();
        String ip = event.ip() != null ? event.ip() : current == null ? null : current.ip();
        try {
            jdbc.update("INSERT INTO " + table + " (id, occurred_at, action, feature, target_type, target_id, service, actor_id, ip, correlation_id, before_state, after_state, context) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                database == AuditProperties.Database.MYSQL ? event.id().toString() : event.id(), Timestamp.from(event.occurredAt()), event.action(), event.feature(),
                event.targetType(), event.targetId(), event.service(), actor, ip, event.correlationId(),
                serialize(event.beforeState()), serialize(event.afterState()), serialize(event.context()));
        } catch (DataAccessException e) {
            // JDBC driver exceptions can contain parameter values; never copy them into application logs.
            LOG.error("Failed to record an audit event in table '{}': {}.", table, AuditFailureDiagnostics.sql(e));
            throw e;
        }
    }

    private String serialize(Object value) {
        if (value == null) return null;
        try {
            return json.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            LOG.error("Failed to serialize an audit event for table '{}'.", table);
            throw new IllegalArgumentException("Could not serialize audit data", e);
        }
    }
}
