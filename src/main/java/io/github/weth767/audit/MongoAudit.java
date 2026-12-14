package io.github.weth767.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.MongoException;
import java.util.Date;
import java.util.Objects;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Stores audit events in a dedicated MongoDB collection. */
public class MongoAudit implements Audit, AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger(MongoAudit.class);
    private final MongoCollection<Document> collection;
    private final MongoClient client;
    private final ObjectMapper json;
    private final AuditContextProvider provider;

    public MongoAudit(MongoClient client, AuditProperties properties, ObjectMapper json, AuditContextProvider provider) {
        String database = properties.getMongoDatabase();
        String name = properties.getMongoCollection();
        if (database == null || !database.matches("[a-zA-Z0-9_-]{1,63}"))
            throw new IllegalArgumentException("Invalid audit MongoDB database name");
        if (name == null || !name.matches("[a-zA-Z_][a-zA-Z0-9_-]{0,119}"))
            throw new IllegalArgumentException("Invalid audit MongoDB collection name");
        this.client = client;
        this.collection = client.getDatabase(database).getCollection(name);
        this.json = json;
        this.provider = provider;
    }

    @Override
    public void close() { client.close(); }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(AuditEvent event) {
        Objects.requireNonNull(event, "Event is required");
        if (event.action() == null || event.action().isBlank()) throw new IllegalArgumentException("Action is required");
        AuditContext current = provider == null || (event.actorId() != null && event.ip() != null)
                ? null : provider.getContext();
        String actor = event.actorId() != null ? event.actorId() : current == null ? null : current.userId();
        String ip = event.ip() != null ? event.ip() : current == null ? null : current.ip();
        Document document = new Document("_id", event.id().toString())
                .append("occurred_at", Date.from(event.occurredAt()))
                .append("action", event.action()).append("feature", event.feature())
                .append("target_type", event.targetType()).append("target_id", event.targetId())
                .append("service", event.service()).append("actor_id", actor).append("ip", ip)
                .append("correlation_id", event.correlationId())
                .append("before_state", asDocument(event.beforeState()))
                .append("after_state", asDocument(event.afterState()))
                .append("context", asDocument(event.context()));
        try {
            collection.insertOne(document);
        } catch (RuntimeException e) {
            if (e instanceof MongoException mongo) {
                LOG.error("Failed to record an audit event in MongoDB: type={}, code={}.",
                        mongo.getClass().getSimpleName(), mongo.getCode());
            } else {
                LOG.error("Failed to record an audit event in MongoDB: type={}.", e.getClass().getSimpleName());
            }
            throw e;
        }
    }

    private Document asDocument(Object value) {
        if (value == null) return null;
        try {
            return Document.parse(json.writeValueAsString(value));
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Could not serialize audit data", e);
        }
    }
}
