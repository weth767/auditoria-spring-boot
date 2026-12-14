# Spring Boot audit library

This Java 17 / Spring Boot 3.4 library records manual business events and, optionally, annotated entity changes in a configurable event table. Hibernate Envers can also maintain separate entity history.

See the [integration guide](GUIA-INTEGRACAO-AUDITORIA.md), [migration guide](COMUNICADO-MIGRACAO-SERVICOS.md), and [Maven Central publishing guide](GUIA-PUBLICACAO-MAVEN-CENTRAL.md).

## Dependency

Install locally with `./mvnw clean install` (Windows: `.\mvnw.cmd clean install`) or use the artifact after it is published:

```xml
<dependency>
    <groupId>io.github.weth767</groupId>
    <artifactId>auditoria-spring-boot</artifactId>
    <version>1.0.0</version>
</dependency>
```

## Configuration

```yaml
audit:
  database: postgresql # or mysql
  table: audit_event # optionally schema-qualified, e.g. public.audit_event
  create-table: true
  entity-events-enabled: false
  revision-context: true
```

These are the defaults. The schema must already exist. Table identifiers must be lowercase and may contain letters, digits and underscores, with an optional schema. Automatic creation requires a JDBC connection and CREATE permission; it creates only the event table. Existing tables are neither validated nor modified. To manage the schema with migrations set `audit.create-table: false`; see the [PostgreSQL event table example](src/main/resources/auditoria/evento-auditoria.sql). Use UTC for MySQL connections and servers.

## Manual events

Inject `io.github.weth767.audit.Audit` and call `record` inside an active Spring transaction:

```java
@Transactional
public void approve(String id) {
    // Perform the business operation in the same transaction.
    audit.record("APPROVE", "Orders", "ORDER", id);
}
```

`AuditEvent` supports an explicit UUID and timestamp, service, actor ID, IP, correlation ID, previous and current states, and context. Missing IDs and timestamps are generated automatically. States and context are maps serialized as JSON. The event is rolled back with the transaction. If a failed operation must leave an event, arrange a separate transaction in the application.

## Annotated entity events

Enable `audit.entity-events-enabled: true`, then explicitly select the entity and basic fields:

```java
import io.github.weth767.audit.AuditEntity;
import io.github.weth767.audit.AuditedField;

@Entity
@AuditEntity(feature = "Products")
public class Product {
    @Id private Long id;
    @AuditedField private String name;
    private String internalNotes;
}
```

Hibernate inserts `CREATE`, `UPDATE` and `DELETE` events into the same configured event table. The selected fields appear as JSON in `before_state` and `after_state`; a create has no previous state and a delete has no current state. Updates affecting only unselected fields do not produce events. The entity name and textual ID identify the target. These operations share the application's transaction. Each flush may produce an event.

Only basic fields or getters are supported, not relationships, collections or components. Use simple IDs with a stable text representation. An update with no available previous state fails. Direct SQL and bulk JPQL/SQL are not observed. Select fields carefully: avoid passwords, tokens and other sensitive information.

## Context and Envers

An optional `AuditContextProvider` bean returns `new AuditContext(userId, ip)` for the current operation. Explicit event actor and IP values each take precedence over the provider. The provider must handle calls outside HTTP requests and obtain identity from an already authenticated principal; configure trusted proxies before relying on forwarded IP addresses.

For a separate entity history, use Hibernate Envers `@Audited`, `@NotAudited` and optionally `@AuditTable`. Create the revision table and each entity history table through migrations; see the integration guide. Envers and annotated event auditing may be used together. Entity history is not created by `audit.create-table`.

## Optional external destinations

The default `audit.destination: jdbc` writes to the application's JDBC data source in its transaction. For an independent SQL database, set `audit.destination: external-jdbc` and provide a `JdbcTemplate` bean named `auditJdbcTemplate` (or set `audit.external-jdbc-template` to its name). Configure `audit.database`, `audit.table` and `audit.create-table` for that destination. The external template must use a different data source; make the application's primary data source explicit when using multiple beans.

To send events to MongoDB, add the optional MongoDB synchronous driver to the application and configure:

```xml
<dependency>
    <groupId>org.mongodb</groupId>
    <artifactId>mongodb-driver-sync</artifactId>
</dependency>
```

```yaml
audit:
  destination: mongodb
  mongo-uri: ${AUDIT_MONGO_URI}
  mongo-database: audit_logs
  mongo-collection: audit_events
```

MongoDB creates the collection on first insert if the account has permission. Both manual and annotated events use the selected destination; Envers remains in the application's relational database. MongoDB document fields use the event column names, with structured JSON states. The URI can include credentials: use a secret manager, TLS, least-privilege accounts and the authentication options appropriate to the server; do not commit credentials. The MongoDB driver is optional and must be supplied by the consumer.

External destinations write synchronously. A write failure propagates and can roll back the business transaction, but there is **no distributed transaction**: an external event can remain after a subsequent business rollback or commit failure, and a network error may leave the write outcome unknown. A transactional outbox and a reliable relay are needed for atomic, retryable delivery. The SQL and MongoDB insert paths treat event values as data; SQL table names are restricted to validated identifiers. Library error logs report SQL state/vendor code or MongoDB exception type/code without copying event values or driver messages. The original exception is propagated and application handlers and database/driver logs may contain sensitive details: configure error handling and logging accordingly. Do not record secrets or unauthorized data.

**Breaking change:** the English API, properties and database columns replace the previous Portuguese names. Existing installations require the [migration guide](COMUNICADO-MIGRACAO-SERVICOS.md) before upgrading.
