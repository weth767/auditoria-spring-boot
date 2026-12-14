# Migration guide: version 1.x to 2.0.0

Version 2.0.0 introduces an English Java API, configuration properties and database schema. This is a breaking change: the old names are not supported automatically. External JDBC and MongoDB destinations are optional; the application's JDBC database remains the default.

**Release status:** `2.0.0` is the proposed release version. This repository currently declares `1.0.0` in its POM; update and publish the new version before expecting consumers to download `2.0.0`. If installing locally, update the POM version before running `clean install`. Maven Central releases are immutable.

Plan a coordinated deployment, make and verify a backup, and test the migration and rollback on an isolated copy of the database. Old and new service versions cannot safely write to the same table while its columns are being renamed unless a separately designed compatibility deployment is in place.

## 1. Update the dependency

Once version 2.0.0 is available to the service, update its Maven dependency:

```xml
<dependency>
    <groupId>io.github.weth767</groupId>
    <artifactId>auditoria-spring-boot</artifactId>
    <version>2.0.0</version>
</dependency>
```

The artifact ID is unchanged. If upgrading from `br.com.findsolucoes:auditoria-icismep`, replace the old dependency and imports as well. Update any explicit component and entity scanning paths, then compile the service to identify references that still use old names.

## 2. Update the Java API

Change the package from `io.github.weth767.auditoria` to `io.github.weth767.audit`. Applications using the still older `br.com.findsolucoes.auditoria` package must also update imports and dependency coordinates. Update component/entity scanning if it explicitly names an old package.

| Previous name | New name |
| --- | --- |
| `Auditoria`, `registrar` | `Audit`, `record` |
| `EventoAuditoria` | `AuditEvent` |
| `ContextoAuditoria`, `ProvedorContextoAuditoria`, `obterContexto` | `AuditContext`, `AuditContextProvider`, `getContext` |
| `AuditarTabela`, `CampoAuditado`, `funcionalidade` | `AuditEntity`, `AuditedField`, `feature` |
| `ConfiguracaoAuditoria`, `AuditoriaJdbc` | `AuditProperties`, `JdbcAudit` |
| `RevisaoAuditoria` | `audit.revision.AuditRevision` |

Record accessors have likewise changed: `ocorridoEm` to `occurredAt`, `acao` to `action`, `funcionalidade` to `feature`, `alvoTipo`/`alvoId` to `targetType`/`targetId`, `servico` to `service`, `atorId` to `actorId`, `correlacaoId` to `correlationId`, `estadoAnterior`/`estadoPosterior` to `beforeState`/`afterState`, `contexto` to `context`, and `usuarioId` to `userId`.

For example, update a manual event:

Before, import `io.github.weth767.auditoria.Auditoria` and call:

```java
auditoria.registrar("APROVAR", "Orders", "ORDER", orderId);
```

After, import `io.github.weth767.audit.Audit` and call the following inside an active Spring transaction:

```java
audit.record("APROVAR", "Orders", "ORDER", orderId);
```

The action in a manual event is supplied by the application; it does not have to be translated. Update constructors, accessor calls, context-provider implementations and annotated entities according to the mapping above. If using automatic entity events, annotate the entity with `@AuditEntity` and the selected basic fields or getters with `@AuditedField`.

## 3. Update configuration

| Previous property | New property |
| --- | --- |
| `auditoria.banco` | `audit.database` |
| `auditoria.tabela` | `audit.table` |
| `auditoria.criar-tabela` | `audit.create-table` |
| `auditoria.entidades-tabela-habilitada` | `audit.entity-events-enabled` |
| `auditoria.revisao-contexto` | `audit.revision-context` |

The new default event table is `audit_event`. Entity events remain disabled by default. Automatic entity actions now use `CREATE`, `UPDATE`, and `DELETE` instead of `CRIAR`, `ALTERAR`, and `EXCLUIR`; update queries and consumers accordingly. Existing manually supplied action values are application-defined.

For example, the following retains the normal JDBC destination and keeps automatic entity events disabled:

```yaml
audit:
  database: postgresql # or mysql
  table: audit_event
  create-table: false # create or migrate the table before application startup
  entity-events-enabled: false
```

Enable `entity-events-enabled` only if automatic event records are wanted. `audit.revision-context` defaults to `true`; see the Envers section below before changing it. Merely changing the table name does not migrate existing data.

## 4. Migrate the event table

The event table columns must be renamed even when retaining an existing table name using `audit.table`. Apply a migration suited to the database, schema, permissions and deployment strategy. The following illustrates PostgreSQL; replace `evento_auditoria` with the actual configured name and coordinate application downtime or compatible rollout:

```sql
ALTER TABLE evento_auditoria RENAME TO audit_event;
ALTER TABLE audit_event RENAME COLUMN ocorrido_em TO occurred_at;
ALTER TABLE audit_event RENAME COLUMN acao TO action;
ALTER TABLE audit_event RENAME COLUMN funcionalidade TO feature;
ALTER TABLE audit_event RENAME COLUMN alvo_tipo TO target_type;
ALTER TABLE audit_event RENAME COLUMN alvo_id TO target_id;
ALTER TABLE audit_event RENAME COLUMN servico TO service;
ALTER TABLE audit_event RENAME COLUMN ator_id TO actor_id;
ALTER TABLE audit_event RENAME COLUMN correlacao_id TO correlation_id;
ALTER TABLE audit_event RENAME COLUMN estado_anterior TO before_state;
ALTER TABLE audit_event RENAME COLUMN estado_posterior TO after_state;
ALTER TABLE audit_event RENAME COLUMN contexto TO context;
```

`id` and `ip` are unchanged. Existing action values are not rewritten by these statements; migrate them only if your reporting semantics require it. For MySQL, adapt and validate `ALTER TABLE ... RENAME COLUMN` syntax against the deployed version. Automatic table creation does not migrate or validate an existing table and may create a new empty table if the name changes.

## 5. Migrate Envers revisions, if used

For the library's Envers revision entity, migrate `revisao_auditoria` to `audit_revision`, `instante` to `revision_timestamp`, and `usuario_id` to `user_id`; `id` and `ip` remain unchanged. For example, after adapting the schema and confirming dependencies in PostgreSQL:

```sql
ALTER TABLE revisao_auditoria RENAME TO audit_revision;
ALTER TABLE audit_revision RENAME COLUMN instante TO revision_timestamp;
ALTER TABLE audit_revision RENAME COLUMN usuario_id TO user_id;
```

Preserve IDs, identity generator state, entity history and foreign keys. Verify how the target database handles references when renaming a table. If using a custom revision entity, assess its schema and `audit.revision-context` separately; do not replace existing revisions with an empty table. The `audit.create-table` setting does not create or migrate Envers tables.

## 6. Choose an optional external event destination

No change is needed to keep events in the application's JDBC database. To use a second SQL database, configure `audit.destination: external-jdbc`, provide a dedicated `JdbcTemplate` bean named `auditJdbcTemplate` (or specify `audit.external-jdbc-template`), and configure that database's `audit.database`, `audit.table` and `audit.create-table`.

To use MongoDB, add the optional `org.mongodb:mongodb-driver-sync` dependency and configure:

```yaml
audit:
  destination: mongodb
  mongo-uri: ${AUDIT_MONGO_URI}
  mongo-database: audit_logs
  mongo-collection: audit_events
```

Protect credentials and configure TLS and appropriate database permissions. These settings affect manual and annotated events; Envers still uses the application's relational database. External writes are synchronous and failures are propagated, but there is no distributed transaction: a written event may survive a later business rollback, and network failures can leave the write outcome uncertain. Use a transactional outbox and reliable relay if atomic delivery is required. See the [integration guide](GUIA-INTEGRACAO-AUDITORIA.md#7-optional-external-event-destination) for a JDBC example and further details.

## 7. Validate and deploy

1. Test the database migrations on an isolated copy and confirm existing events and Envers revisions remain queryable.
2. Compile the service with the new dependency and start it with the new properties. Confirm that no old package or configuration names remain.
3. Record a manual event, verify actor/IP context if used, and test annotated entity create, update and delete if enabled.
4. Test rollback and audit-destination failures. For external destinations, verify the independent transaction behavior described above and test against the actual database infrastructure.
5. Coordinate the database migration and service deployment. Confirm reporting queries handle both historical and new action values, and retain a tested recovery procedure.
