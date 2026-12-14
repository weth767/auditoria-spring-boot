package exemplo.consumidor;

import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Id;
import io.github.weth767.audit.Audit;
import io.github.weth767.audit.AuditEntity;
import io.github.weth767.audit.AuditedField;
import org.hibernate.envers.Audited;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:consumidor;DB_CLOSE_DELAY=-1", "spring.jpa.hibernate.ddl-auto=create-drop"})
class IntegractionConsumidorTest {
    @SpringBootConfiguration @EnableAutoConfiguration @EntityScan(basePackageClasses = IntegractionConsumidorTest.class)
    static class Aplicaction { }

    @Entity(name = "ItemConsumidor") @Audited @AuditEntity
    static class Item {
        @Id Long id;
        @AuditedField String nome;
    }

    @Autowired EntityManager entityManager;
    @Autowired PlatformTransactionManager gerente;
    @Autowired JdbcTemplate jdbc;
    @Autowired Audit audit;

    @Test
    void registraRevisaoSemProvedorEmAplicactionComEntityScanProprio() {
        new TransactionTemplate(gerente).executeWithoutResult(status -> {
            Item item = new Item();
            item.id = 1L;
            item.nome = "exemplo";
            entityManager.persist(item);
            audit.record("CREATE", "Itens", "ITEM", "1");
        });
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_revision WHERE user_id IS NULL AND ip IS NULL", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_event WHERE actor_id IS NULL AND ip IS NULL", Integer.class)).isEqualTo(1);
    }
}
