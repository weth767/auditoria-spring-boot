package io.github.weth767.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import java.util.Map;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class MongoAuditTest {
    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void logsFailureCodeWithoutSensitiveDriverMessageAndPropagatesError(CapturedOutput output) {
        MongoClient client = mock(MongoClient.class);
        MongoDatabase database = mock(MongoDatabase.class);
        @SuppressWarnings("unchecked") MongoCollection<Document> collection = mock(MongoCollection.class);
        when(client.getDatabase("auditdb")).thenReturn(database);
        when(database.getCollection("events")).thenReturn(collection);
        doThrow(new com.mongodb.MongoException(123, "sensitive-value")).when(collection).insertOne(any(Document.class));
        AuditProperties properties = new AuditProperties();
        properties.setMongoDatabase("auditdb");
        properties.setMongoCollection("events");
        MongoAudit audit = new MongoAudit(client, properties, new ObjectMapper(), null);
        assertThatThrownBy(() -> audit.record(new AuditEvent("TEST", null, null, null)))
                .isInstanceOf(com.mongodb.MongoException.class).hasMessageContaining("sensitive-value");
        assertThat(output.getOut()).contains("MongoException", "code=123").doesNotContain("sensitive-value");
    }
    @Test
    void reportsMissingMongoDriverWhenSelected() {
        new ApplicationContextRunner().withClassLoader(new FilteredClassLoader("com.mongodb"))
                .withConfiguration(AutoConfigurations.of(AuditAutoConfiguration.class))
                .withPropertyValues("audit.destination=mongodb")
                .run(context -> assertThat(context.getStartupFailure())
                        .hasRootCauseInstanceOf(IllegalStateException.class)
                        .rootCause().hasMessageContaining("mongodb-driver-sync"));
    }
    @Test
    void mongoDestinationCreatesAuditBeanOnlyWhenSelected() {
        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(AuditAutoConfiguration.class))
                .withPropertyValues("audit.destination=mongodb", "audit.mongo-uri=mongodb://localhost:27017/?serverSelectionTimeoutMS=500",
                        "audit.mongo-database=auditdb", "audit.mongo-collection=events")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(Audit.class);
                    assertThat(context.getBean(Audit.class)).isInstanceOf(MongoAudit.class);
                    assertThat(context).doesNotHaveBean(MongoClient.class);
                });
    }
    @Test
    void insertsDataAsDocumentAndUsesContext() {
        MongoClient client = mock(MongoClient.class);
        MongoDatabase database = mock(MongoDatabase.class);
        @SuppressWarnings("unchecked") MongoCollection<Document> collection = mock(MongoCollection.class);
        when(client.getDatabase("auditdb")).thenReturn(database);
        when(database.getCollection("events")).thenReturn(collection);
        AuditProperties properties = new AuditProperties();
        properties.setMongoDatabase("auditdb");
        properties.setMongoCollection("events");
        MongoAudit audit = new MongoAudit(client, properties, new ObjectMapper(), () -> new AuditContext("user", "127.0.0.1"));
        String payload = "'); db.events.drop(); //";
        audit.record(new AuditEvent(payload, "feature", "target", "1", null, null, null,
                Map.of("value", payload), null, null));
        ArgumentCaptor<Document> captor = ArgumentCaptor.forClass(Document.class);
        verify(collection).insertOne(captor.capture());
        Document document = captor.getValue();
        assertThat(document.getString("action")).isEqualTo(payload);
        assertThat(document.get("before_state", Document.class).getString("value")).isEqualTo(payload);
        assertThat(document.getString("actor_id")).isEqualTo("user");
        assertThat(document.getString("ip")).isEqualTo("127.0.0.1");
    }

    @Test
    void rejectsInvalidDatabaseAndCollectionNames() {
        AuditProperties properties = new AuditProperties();
        properties.setMongoDatabase("audit;drop");
        assertThatThrownBy(() -> new MongoAudit(mock(MongoClient.class), properties, new ObjectMapper(), null))
                .isInstanceOf(IllegalArgumentException.class);
        properties.setMongoDatabase("audit");
        properties.setMongoCollection("$cmd");
        assertThatThrownBy(() -> new MongoAudit(mock(MongoClient.class), properties, new ObjectMapper(), null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
