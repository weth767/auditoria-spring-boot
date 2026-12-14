package io.github.weth767.audit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import javax.sql.DataSource;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(classes = ExternalJdbcIntegrationTest.Application.class, properties = {
        "spring.datasource.url=jdbc:h2:mem:business_external;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop", "audit.destination=external-jdbc",
        "audit.table=external_events"})
class ExternalJdbcIntegrationTest {
    @SpringBootConfiguration @EnableAutoConfiguration
    static class Application {
        @Bean JdbcTemplate auditJdbcTemplate() {
            return new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:audit_external;DB_CLOSE_DELAY=-1", "sa", ""));
        }
    }
    @Autowired Audit audit;
    @Autowired JdbcTemplate auditJdbcTemplate;
    @Autowired PlatformTransactionManager transactions;
    @Autowired DataSource businessDataSource;

    @Test void recordsInExternalDatabaseEvenIfBusinessTransactionRollsBack() {
        auditJdbcTemplate.update("DELETE FROM external_events");
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            audit.record("TEST", null, null, null);
            status.setRollbackOnly();
        });
        assertThat(auditJdbcTemplate.queryForObject("SELECT count(*) FROM external_events", Integer.class)).isEqualTo(1);
    }

    @Test void externalWriteFailureRollsBackBusinessTransaction() {
        JdbcTemplate business = new JdbcTemplate(businessDataSource);
        business.execute("CREATE TABLE IF NOT EXISTS business_test (id INT PRIMARY KEY)");
        business.update("DELETE FROM business_test");
        auditJdbcTemplate.execute("DROP TABLE external_events");
        try {
            assertThatThrownBy(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
                business.update("INSERT INTO business_test (id) VALUES (?)", 1);
                audit.record("TEST", null, null, null);
            })).isInstanceOf(org.springframework.dao.DataAccessException.class);
            assertThat(business.queryForObject("SELECT count(*) FROM business_test", Integer.class)).isZero();
        } finally {
            AuditProperties properties = new AuditProperties();
            properties.setTable("external_events");
            AuditTableCreator.createIfNecessary(auditJdbcTemplate, properties);
        }
    }
}
