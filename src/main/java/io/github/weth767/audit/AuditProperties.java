package io.github.weth767.audit;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "audit")
public class AuditProperties {
    private String table = "audit_event";
    private Database database = Database.POSTGRESQL;
    private boolean createTable = true;
    private Destination destination = Destination.JDBC;
    private String externalJdbcTemplate = "auditJdbcTemplate";
    private String mongoUri;
    private String mongoDatabase;
    private String mongoCollection = "audit_event";

    public enum Database { POSTGRESQL, MYSQL }
    public enum Destination { JDBC, EXTERNAL_JDBC, MONGODB }

    public Destination getDestination() { return destination; }
    public void setDestination(Destination destination) { this.destination = destination; }
    public String getExternalJdbcTemplate() { return externalJdbcTemplate; }
    public void setExternalJdbcTemplate(String name) { this.externalJdbcTemplate = name; }
    public String getMongoUri() { return mongoUri; }
    public void setMongoUri(String mongoUri) { this.mongoUri = mongoUri; }
    public String getMongoDatabase() { return mongoDatabase; }
    public void setMongoDatabase(String mongoDatabase) { this.mongoDatabase = mongoDatabase; }
    public String getMongoCollection() { return mongoCollection; }
    public void setMongoCollection(String mongoCollection) { this.mongoCollection = mongoCollection; }

    public String getTable() {
        return table;
    }

    public void setTable(String table) {
        this.table = table;
    }

    public Database getDatabase() { return database; }
    public void setDatabase(Database database) { this.database = database; }
    public boolean isCreateTable() { return createTable; }
    public void setCreateTable(boolean createTable) { this.createTable = createTable; }

    String validatedTableName() {
        if (table == null || !table.matches("[a-z_][a-z0-9_]*(\\.[a-z_][a-z0-9_]*)?")) {
            throw new IllegalArgumentException("Invalid audit table: use lowercase identifiers, optionally preceded by a schema");
        }
        return table;
    }
}
