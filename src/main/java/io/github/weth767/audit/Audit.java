package io.github.weth767.audit;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Records audit events. */
public interface Audit {
    void record(AuditEvent event);

    @Transactional(propagation = Propagation.MANDATORY)
    default void record(String action, String feature, String targetType, String targetId) {
        record(new AuditEvent(action, feature, targetType, targetId));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    default void record(UUID id, Instant occurredAt, String action, String feature,
                           String targetType, String targetId) {
        record(new AuditEvent(id, occurredAt, action, feature, targetType, targetId));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    default void record(UUID id, String action, String feature, String targetType, String targetId) {
        record(id, null, action, feature, targetType, targetId);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    default void record(Instant occurredAt, String action, String feature, String targetType, String targetId) {
        record(null, occurredAt, action, feature, targetType, targetId);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    default void record(String action, String feature, String targetType, String targetId,
                           String service, String actorId, String correlationId,
                           Map<String, ?> beforeState, Map<String, ?> afterState, Map<String, ?> context) {
        record(new AuditEvent(action, feature, targetType, targetId, service, actorId, correlationId,
                beforeState, afterState, context));
    }
}
