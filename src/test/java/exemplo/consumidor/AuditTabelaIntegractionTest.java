package exemplo.consumidor;

import io.github.weth767.audit.AuditEntity;
import io.github.weth767.audit.AuditedField;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Id;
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

@SpringBootTest(classes = AuditTabelaIntegractionTest.Aplicaction.class, properties = {
    "spring.datasource.url=jdbc:h2:mem:table;DB_CLOSE_DELAY=-1",
    "spring.jpa.hibernate.ddl-auto=create-drop", "audit.table=eventos_teste",
    "audit.entity-events-enabled=true" })
class AuditTabelaIntegractionTest {
    @SpringBootConfiguration @EnableAutoConfiguration @EntityScan(basePackageClasses = AuditTabelaIntegractionTest.class)
    static class Aplicaction { }

    @Entity(name = "ProdutoTabela") @AuditEntity(feature = "Produtos")
    static class Produto {
        @Id Long id;
        @AuditedField String nome;
        @AuditedField byte[] codigo;
        String segredo;
    }

    @Autowired EntityManager em;
    @Autowired PlatformTransactionManager gerente;
    @Autowired JdbcTemplate jdbc;

    @Test void registraOperacoesNaTabelaConfiguradaEReverteComTransaction() {
        TransactionTemplate tx = new TransactionTemplate(gerente);
        tx.executeWithoutResult(s -> { Produto p = new Produto(); p.id = 42L; p.nome = "Inicial"; p.codigo = new byte[] {1, 2}; p.segredo = "privado"; em.persist(p); });
        tx.executeWithoutResult(s -> em.find(Produto.class, 42L).nome = "Novo");
        tx.executeWithoutResult(s -> em.find(Produto.class, 42L).segredo = "outro");
        tx.executeWithoutResult(s -> { em.find(Produto.class, 42L).nome = "Revertido"; em.flush(); s.setRollbackOnly(); });
        tx.executeWithoutResult(s -> em.remove(em.find(Produto.class, 42L)));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM eventos_teste", Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT before_state FROM eventos_teste WHERE action='UPDATE'", String.class)).contains("Inicial").doesNotContain("segredo");
        assertThat(jdbc.queryForObject("SELECT after_state FROM eventos_teste WHERE action='UPDATE'", String.class)).contains("Novo");
        assertThat(jdbc.queryForObject("SELECT target_id FROM eventos_teste WHERE action='CREATE'", String.class)).isEqualTo("42");
        assertThat(jdbc.queryForObject("SELECT after_state FROM eventos_teste WHERE action='DELETE'", String.class)).isNull();
    }
}
