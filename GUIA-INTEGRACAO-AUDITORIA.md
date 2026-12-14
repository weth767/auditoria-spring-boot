# Audit library integration guide

This guide targets Java 17, Spring Boot 3.4, Spring Data JPA and Hibernate. Test first on an isolated database. H2 compatibility modes are covered by automated tests; validate migrations and transactions against the application's actual PostgreSQL or MySQL database.

## 1. Install and configure

Run `.\mvnw.cmd clean install` on Windows or `./mvnw clean install` on Linux/macOS. Add `io.github.weth767:auditoria-spring-boot:1.0.0` to the consumer's Maven dependencies. The artifact must be installed locally or published to a repository available to the consumer.

```yaml
audit:
  database: postgresql
  table: audit_event
  create-table: true
```

Use `mysql` for MySQL. A schema-qualified name such as `public.audit_event` is accepted if the schema exists. Automatic creation only creates the event table; it does not modify existing tables or create Envers tables. For migration-managed schemas use `create-table: false` and adapt the [PostgreSQL SQL example](src/main/resources/auditoria/evento-auditoria.sql). MySQL should use a transactional engine and UTC connection/server settings.

## 2. Record business events

```java
import io.github.weth767.audit.Audit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {
    private final Audit audit;
    public OrderService(Audit audit) { this.audit = audit; }

    @Transactional
    public void approve(String orderId) {
        // Update the order in this transaction.
        audit.record("APPROVE", "Orders", "ORDER", orderId);
    }
}
```

The action is required; other target fields can be null. UUID and timestamp are generated automatically. The overload taking service, actor, correlation ID, before/after maps and context records those values as JSON. Use the full `AuditEvent` constructor to set the IP or explicit UUID/time. `Map.of` does not allow null values. The JDBC event participates in the active transaction and is rolled back with it.

## 3. Supply user and IP

Provide a Spring bean when context is available:

```java
@Bean
AuditContextProvider auditContextProvider() {
    return () -> new AuditContext(currentAuthenticatedUserId(), currentRequestIp());
}
```

Import `io.github.weth767.audit.AuditContext` and `AuditContextProvider`; implement the two example methods in the application. Return null for unavailable values and obtain identity from a validated authentication context, not the raw JWT. An explicit event actor or IP takes precedence individually. Calls can occur outside a web request; async tasks need context propagation. Configure trusted proxies when resolving client IPs. The provider is also consulted by the library's Envers revision listener.

## 4. Audit annotated entities in the event table

Set `audit.entity-events-enabled: true`. Add `@AuditEntity(feature = "Products")` to a JPA entity and `@AuditedField` to each basic field or getter to record. See the [README example](README.md#annotated-entity-events). Hibernate creates `CREATE`, `UPDATE` and `DELETE` events in the same configured table as manual events, without requiring Envers tables. The default is disabled. Only selected fields appear in JSON states, and changes only to other fields do not create an update event.

Relationships, components and collections are unsupported; use stable simple IDs. An unavailable old state causes an error. SQL and bulk JPQL operations bypass these listeners. A flush can produce multiple events within a transaction. Never select secrets or data that should not be retained.

## 5. Set up Envers history (optional)

Use `org.hibernate.envers.Audited` on selected fields or the entity, `NotAudited` to exclude fields, and `AuditTable` to choose a history table. Prepare the revision table using the examples for [PostgreSQL](src/main/resources/auditoria/revisao-postgresql.sql) or [MySQL](src/main/resources/auditoria/revisao-mysql.sql), then create one history table per entity matching Hibernate's physical naming, types, mappings and foreign keys. For a simple entity with `id` and `name` as VARCHAR:

```sql
CREATE TABLE product_aud (
    id VARCHAR(255) NOT NULL,
    rev INTEGER NOT NULL,
    revtype SMALLINT,
    name VARCHAR(255),
    PRIMARY KEY (id, rev),
    FOREIGN KEY (rev) REFERENCES audit_revision (id)
);
```

Adapt the example for the actual mappings, schema, inheritance and relationships. If Envers is already in use, plan migration of the existing revision IDs and foreign keys instead of replacing its history. `audit.revision-context: false` disables automatic inclusion of the library revision entity when its package is not otherwise scanned; the application's own revision entity must then obtain context itself.

## 6. Verify

Create and update an annotated entity, modify an unselected field, and delete the entity. Check `SELECT * FROM audit_event ORDER BY occurred_at DESC`. Verify actor and IP when provided, and ensure only selected values are present. Force a rollback and confirm both business and audit changes are rolled back. If using Envers, inspect the entity history and `audit_revision` too. No query endpoint, retention policy or export functionality is supplied by the library.

Existing users must consult the [breaking-change migration guide](COMUNICADO-MIGRACAO-SERVICOS.md).

## 7. Optional external event destination

For MongoDB, add `org.mongodb:mongodb-driver-sync` and set `audit.destination=mongodb`, `audit.mongo-uri`, `audit.mongo-database` and optionally `audit.mongo-collection` (default `audit_event`). Store the URI securely. For a second SQL database, set `audit.destination=external-jdbc` and provide a separate `JdbcTemplate` bean called `auditJdbcTemplate`, or set `audit.external-jdbc-template` to its bean name. Set `audit.database` to that database's dialect and choose its table using `audit.table`. The default remains the application's JDBC data source.

For example, the consumer can create the external template without replacing its primary `DataSource`:

```java
@Bean
JdbcTemplate auditJdbcTemplate(
        @Value("${AUDIT_JDBC_URL}") String url,
        @Value("${AUDIT_JDBC_USER}") String user,
        @Value("${AUDIT_JDBC_PASSWORD}") String password) {
    return new JdbcTemplate(new DriverManagerDataSource(url, user, password));
}
```

Import `org.springframework.context.annotation.Bean`, `org.springframework.beans.factory.annotation.Value`, `org.springframework.jdbc.core.JdbcTemplate` and `org.springframework.jdbc.datasource.DriverManagerDataSource`. Supply a JDBC driver and credentials through the service environment. This example opens unpooled connections; a production service may use a separately managed connection pool. Its external data source must not replace the application's primary data source.

See the [README](README.md#optional-external-destinations) for configuration and transaction limitations. External writes are independent: they can survive a business rollback, and errors are propagated. Test network failures, duplicates, authorization and rollback with the actual infrastructure before enabling this option. This setting changes the event destination only; Envers uses the application's database.
