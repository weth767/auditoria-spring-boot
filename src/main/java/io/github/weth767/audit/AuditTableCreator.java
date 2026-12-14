package io.github.weth767.audit;

import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DataAccessException;

/** Creates the event table without changing existing tables. */
final class AuditTableCreator {
    private static final Logger LOG = LoggerFactory.getLogger(AuditTableCreator.class);
    private AuditTableCreator() { }

    static void createIfNecessary(JdbcTemplate jdbc, AuditProperties config) {
        String table = config.validatedTableName();
        AuditProperties.Database database = Objects.requireNonNull(config.getDatabase(), "Audit database is required");
        if (!config.isCreateTable()) return;
        String id = database == AuditProperties.Database.MYSQL ? "CHAR(36)" : "UUID";
        String timestamp = database == AuditProperties.Database.MYSQL ? "DATETIME(6)" : "TIMESTAMP WITH TIME ZONE";
        String text = database == AuditProperties.Database.MYSQL ? "LONGTEXT" : "TEXT";
        try {
            jdbc.execute("CREATE TABLE IF NOT EXISTS " + table + " ("
                + "id " + id + " PRIMARY KEY, occurred_at " + timestamp + " NOT NULL, "
                + "action VARCHAR(255) NOT NULL, feature VARCHAR(255), target_type VARCHAR(255), "
                + "target_id VARCHAR(255), service VARCHAR(255), actor_id VARCHAR(255), ip VARCHAR(45), correlation_id VARCHAR(255), "
                + "before_state " + text + ", after_state " + text + ", context " + text + ")"
                + (database == AuditProperties.Database.MYSQL ? " ENGINE=InnoDB" : ""));
        } catch (DataAccessException e) {
            LOG.error("Failed to create audit table '{}': {}. Check the connection, schema and permissions.",
                    table, AuditFailureDiagnostics.sql(e));
            throw new IllegalStateException("Could not create audit table '" + table
                    + "'. Check the connection, audit.database, schema and CREATE permission. "
                    + "To manage the table externally, set audit.create-table=false and create it before recording events.", e);
        }
    }
}
