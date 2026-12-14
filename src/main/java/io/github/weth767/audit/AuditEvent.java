package io.github.weth767.audit;

import java.time.Instant;
import java.util.UUID;
import java.util.Map;

/** Data recorded for an audit event. */
public record AuditEvent(
        UUID id,
        Instant occurredAt,
        String action,
        String feature,
        String targetType,
        String targetId,
        String service,
        String actorId,
        String correlationId,
        Map<String, ?> beforeState,
        Map<String, ?> afterState,
        Map<String, ?> context,
        String ip
) {
    public AuditEvent {
        if (id == null) id = UUID.randomUUID();
        if (occurredAt == null) occurredAt = Instant.now();
    }

    public AuditEvent(UUID id, Instant occurredAt, String action, String feature,
                           String targetType, String targetId, String service, String actorId, String correlationId,
                           Map<String, ?> beforeState, Map<String, ?> afterState, Map<String, ?> context) {
        this(id, occurredAt, action, feature, targetType, targetId, service, actorId, correlationId,
                beforeState, afterState, context, null);
    }

    public AuditEvent(String action, String feature, String targetType, String targetId) {
        this(null, null, action, feature, targetType, targetId);
    }

    public AuditEvent(String action, String feature, String targetType, String targetId,
                           String service, String actorId, String correlationId,
                           Map<String, ?> beforeState, Map<String, ?> afterState, Map<String, ?> context) {
        this(null, null, action, feature, targetType, targetId, service, actorId, correlationId,
                beforeState, afterState, context);
    }

    public AuditEvent(UUID id, Instant occurredAt, String action, String feature,
                           String targetType, String targetId) {
        this(id, occurredAt, action, feature, targetType, targetId, null, null, null, null, null, null);
    }
}
