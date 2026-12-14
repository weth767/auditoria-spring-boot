package io.github.weth767.audit;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.hibernate.boot.Metadata;
import org.hibernate.boot.spi.BootstrapContext;
import org.hibernate.bytecode.enhance.spi.LazyPropertyInitializer;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.event.service.spi.EventListenerRegistry;
import org.hibernate.event.spi.EventType;
import org.hibernate.event.spi.PostDeleteEvent;
import org.hibernate.event.spi.PostDeleteEventListener;
import org.hibernate.event.spi.PostInsertEvent;
import org.hibernate.event.spi.PostInsertEventListener;
import org.hibernate.event.spi.PostUpdateEvent;
import org.hibernate.event.spi.PostUpdateEventListener;
import org.hibernate.integrator.spi.Integrator;
import org.hibernate.jpa.boot.spi.IntegratorProvider;
import org.hibernate.persister.entity.EntityPersister;
import org.hibernate.service.spi.SessionFactoryServiceRegistry;
import org.hibernate.type.Type;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@ConditionalOnProperty(prefix = "audit", name = "entity-events-enabled", havingValue = "true")
public class EntityAuditAutoConfiguration {
    @Bean
    HibernatePropertiesCustomizer entityAuditCustomizer(ObjectProvider<Audit> audit) {
        return properties -> {
            Object previous = properties.get("hibernate.integrator_provider");
            IntegratorProvider existing = previous instanceof IntegratorProvider p ? p : null;
            if (previous != null && existing == null) {
                throw new IllegalStateException("Hibernate integrator provider is incompatible with entity auditing");
            }
            properties.put("hibernate.integrator_provider", (IntegratorProvider) () -> {
                List<Integrator> integrators = new ArrayList<>();
                if (existing != null) integrators.addAll(existing.getIntegrators());
                integrators.add(new AuditIntegrator(audit));
                return integrators;
            });
        };
    }

    static class AuditIntegrator implements Integrator {
        private final ObjectProvider<Audit> audit;
        AuditIntegrator(ObjectProvider<Audit> audit) { this.audit = audit; }

        @Override
        public void integrate(Metadata metadata, BootstrapContext context, SessionFactoryImplementor factory) {
            EventListenerRegistry registry = factory.getServiceRegistry().getService(EventListenerRegistry.class);
            AuditListener listener = new AuditListener(audit);
            registry.appendListeners(EventType.POST_INSERT, listener);
            registry.appendListeners(EventType.POST_UPDATE, listener);
            registry.appendListeners(EventType.POST_DELETE, listener);
        }

        @Override
        public void disintegrate(SessionFactoryImplementor factory, SessionFactoryServiceRegistry registry) { }
    }

    static class AuditListener implements PostInsertEventListener, PostUpdateEventListener, PostDeleteEventListener {
        private final ObjectProvider<Audit> audit;
        AuditListener(ObjectProvider<Audit> audit) { this.audit = audit; }

        @Override public void onPostInsert(PostInsertEvent e) { record("CREATE", e.getPersister(), e.getId(), null, e.getState()); }
        @Override public void onPostUpdate(PostUpdateEvent e) {
            if (e.getPersister().getMappedClass().isAnnotationPresent(AuditEntity.class) && e.getOldState() == null)
                throw new IllegalStateException("Previous state is unavailable for auditing " + e.getPersister().getEntityName());
            record("UPDATE", e.getPersister(), e.getId(), e.getOldState(), e.getState());
        }
        @Override public void onPostDelete(PostDeleteEvent e) { record("DELETE", e.getPersister(), e.getId(), e.getDeletedState(), null); }
        @Override public boolean requiresPostCommitHandling(EntityPersister persister) { return false; }

        private void record(String action, EntityPersister persister, Object id, Object[] previous, Object[] current) {
            Class<?> entityClass = persister.getMappedClass();
            AuditEntity annotation = entityClass.getAnnotation(AuditEntity.class);
            if (annotation == null) return;
            Map<String, Object> before = state(entityClass, persister, previous);
            Map<String, Object> after = state(entityClass, persister, current);
            if ("UPDATE".equals(action) && statesEqual(before, after)) return;
            String feature = annotation.feature().isBlank() ? null : annotation.feature();
            audit.getObject().record(new AuditEvent(action, feature, persister.getEntityName(),
                    String.valueOf(id), null, null, null, before, after, null));
        }

        private boolean statesEqual(Map<String, Object> before, Map<String, Object> after) {
            if (!before.keySet().equals(after.keySet())) return false;
            for (String field : before.keySet()) {
                if (!java.util.Objects.deepEquals(before.get(field), after.get(field))) return false;
            }
            return true;
        }

        private Map<String, Object> state(Class<?> entityClass, EntityPersister persister, Object[] values) {
            if (values == null) return null;
            Map<String, Object> result = new LinkedHashMap<>();
            String[] names = persister.getPropertyNames();
            Type[] types = persister.getPropertyTypes();
            for (int i = 0; i < names.length; i++) {
                if (!selected(entityClass, names[i])) continue;
                if (types[i].isAssociationType() || types[i].isCollectionType() || types[i].isComponentType())
                    throw new IllegalArgumentException("Audited field must be basic: " + entityClass.getName() + "." + names[i]);
                if (values[i] == LazyPropertyInitializer.UNFETCHED_PROPERTY)
                    throw new IllegalStateException("Audited field is not loaded: " + entityClass.getName() + "." + names[i]);
                result.put(names[i], values[i]);
            }
            return result;
        }

        private boolean selected(Class<?> entityClass, String name) {
            String suffix = Character.toUpperCase(name.charAt(0)) + name.substring(1);
            for (Class<?> current = entityClass; current != null; current = current.getSuperclass()) {
                try { Field field = current.getDeclaredField(name); if (field.isAnnotationPresent(AuditedField.class)) return true; }
                catch (NoSuchFieldException ignored) { }
                for (String prefix : List.of("get", "is")) {
                    try { Method method = current.getDeclaredMethod(prefix + suffix); if (method.isAnnotationPresent(AuditedField.class)) return true; }
                    catch (NoSuchMethodException ignored) { }
                }
            }
            return false;
        }
    }
}
