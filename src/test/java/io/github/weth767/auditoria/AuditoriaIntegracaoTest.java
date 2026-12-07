package io.github.weth767.auditoria;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import org.hibernate.envers.Audited;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.NotAudited;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:auditoria;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "auditoria.tabela=log_personalizado"
})
class AuditoriaIntegracaoTest {
    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class Aplicacao {
        static final ThreadLocal<ContextoAuditoria> CONTEXTO = new ThreadLocal<>();
        @Bean ProvedorContextoAuditoria provedorContextoAuditoria() { return CONTEXTO::get; }
    }

    @Entity(name = "ExemploAuditoria")
    @AuditTable(value = "historico_exemplo")
    static class Exemplo {
        @Id @GeneratedValue Long id;
        @Audited String nome;
        String segredo;
    }

    @Entity(name = "ExemploCompleto")
    @Audited
    @AuditTable(value = "historico_completo")
    static class ExemploCompleto {
        @Id @GeneratedValue Long id;
        String nome;
        String situacao;
        @NotAudited String segredo;
    }

    @Autowired Auditoria auditoria;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired EntityManager entityManager;

    @BeforeEach
    void preparar() {
        Aplicacao.CONTEXTO.remove();
        jdbc.execute("DELETE FROM log_personalizado");
    }

    @Test
    void preencheContextoNosEventosERevisoesPreservandoValoresExplicitos() {
        Aplicacao.CONTEXTO.set(new ContextoAuditoria("usuario-jwt", "192.0.2.1"));
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        Long id = tx.execute(status -> {
            auditoria.registrar("CRIAR", "Solicitações", "SOLICITACAO", "1");
            auditoria.registrar(new EventoAuditoria(null, null, "APROVAR", null, null, null,
                    null, "usuario-explicito", null, null, null, null, "192.0.2.2"));
            auditoria.registrar(new EventoAuditoria(null, null, "EDITAR", null, null, null,
                    null, "outro-usuario", null, null, null, null, null));
            Exemplo entidade = new Exemplo();
            entidade.nome = "Com contexto";
            entityManager.persist(entidade);
            entityManager.flush();
            return entidade.id;
        });
        assertThat(jdbc.queryForObject("SELECT ator_id FROM log_personalizado WHERE acao = 'CRIAR'", String.class)).isEqualTo("usuario-jwt");
        assertThat(jdbc.queryForObject("SELECT ip FROM log_personalizado WHERE acao = 'CRIAR'", String.class)).isEqualTo("192.0.2.1");
        assertThat(jdbc.queryForObject("SELECT ator_id FROM log_personalizado WHERE acao = 'APROVAR'", String.class)).isEqualTo("usuario-explicito");
        assertThat(jdbc.queryForObject("SELECT ip FROM log_personalizado WHERE acao = 'APROVAR'", String.class)).isEqualTo("192.0.2.2");
        assertThat(jdbc.queryForObject("SELECT ator_id FROM log_personalizado WHERE acao = 'EDITAR'", String.class)).isEqualTo("outro-usuario");
        assertThat(jdbc.queryForObject("SELECT ip FROM log_personalizado WHERE acao = 'EDITAR'", String.class)).isEqualTo("192.0.2.1");
        assertThat(jdbc.queryForObject("SELECT r.usuario_id FROM revisao_auditoria r JOIN historico_exemplo h ON h.rev = r.id WHERE h.id = ?", String.class, id)).isEqualTo("usuario-jwt");
        assertThat(jdbc.queryForObject("SELECT r.ip FROM revisao_auditoria r JOIN historico_exemplo h ON h.rev = r.id WHERE h.id = ?", String.class, id)).isEqualTo("192.0.2.1");
        Aplicacao.CONTEXTO.remove();
    }

    @Test
    void gravaNaTabelaConfiguradaEReverteComATransacao() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(status -> auditoria.registrar(evento()));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM log_personalizado", Integer.class)).isEqualTo(1);
        tx.executeWithoutResult(status -> {
            auditoria.registrar(evento());
            status.setRollbackOnly();
        });
        assertThat(jdbc.queryForObject("SELECT count(*) FROM log_personalizado", Integer.class)).isEqualTo(1);
    }

    @Test
    void exigeTransacaoExistente() {
        assertThatThrownBy(() -> auditoria.registrar(evento())).isInstanceOf(IllegalTransactionStateException.class);
        assertThatThrownBy(() -> auditoria.registrar("APROVAR", "Solicitações", "SOLICITACAO", "1"))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void sobrecargasGeramIdEInstanteOuPreservamOsInformados() {
        UUID idInformado = UUID.randomUUID();
        Instant dataInformada = Instant.parse("2026-01-02T10:15:30Z");
        Instant inicio = Instant.now();
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(status -> {
            auditoria.registrar("CRIAR", "Solicitações", "SOLICITACAO", "1");
            auditoria.registrar(idInformado, dataInformada, "APROVAR", "Solicitações", "SOLICITACAO", "1");
            auditoria.registrar(new EventoAuditoria(null, null, "ENVIAR", null, null, null));
        });
        assertThat(jdbc.queryForObject("SELECT id FROM log_personalizado WHERE acao = 'CRIAR'", UUID.class)).isNotNull();
        Instant gerado = jdbc.queryForObject("SELECT ocorrido_em FROM log_personalizado WHERE acao = 'CRIAR'", java.sql.Timestamp.class).toInstant();
        assertThat(gerado).isBetween(inicio.minusSeconds(1), Instant.now().plusSeconds(1));
        assertThat(jdbc.queryForObject("SELECT id FROM log_personalizado WHERE acao = 'APROVAR'", UUID.class)).isEqualTo(idInformado);
        assertThat(jdbc.queryForObject("SELECT ocorrido_em FROM log_personalizado WHERE acao = 'APROVAR'", java.sql.Timestamp.class).toInstant()).isEqualTo(dataInformada);
        assertThat(jdbc.queryForObject("SELECT id FROM log_personalizado WHERE acao = 'ENVIAR'", UUID.class)).isNotNull();
    }

    @Test
    void enversRegistraCamposSelecionadosERespeitaRollback() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        Long id = tx.execute(status -> {
            Exemplo entidade = new Exemplo();
            entidade.nome = "Primeiro";
            entidade.segredo = "não auditado";
            entityManager.persist(entidade);
            entityManager.flush();
            return entidade.id;
        });
        tx.executeWithoutResult(status -> entityManager.find(Exemplo.class, id).nome = "Segundo");
        tx.executeWithoutResult(status -> entityManager.find(Exemplo.class, id).segredo = "outro segredo");
        tx.executeWithoutResult(status -> {
            entityManager.find(Exemplo.class, id).nome = "Revertido";
            entityManager.flush();
            status.setRollbackOnly();
        });
        assertThat(jdbc.queryForObject("SELECT count(*) FROM historico_exemplo WHERE id = ?", Integer.class, id)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM information_schema.columns WHERE table_name = 'HISTORICO_EXEMPLO' AND column_name = 'SEGREDO'", Integer.class)).isZero();
    }

    @Test
    void enversAuditaTodosOsCamposDaClasseExcetoOsExcluidos() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        Long id = tx.execute(status -> {
            ExemploCompleto entidade = new ExemploCompleto();
            entidade.nome = "Produto";
            entidade.situacao = "ATIVO";
            entidade.segredo = "reservado";
            entityManager.persist(entidade);
            entityManager.flush();
            return entidade.id;
        });
        tx.executeWithoutResult(status -> entityManager.find(ExemploCompleto.class, id).situacao = "INATIVO");
        tx.executeWithoutResult(status -> entityManager.find(ExemploCompleto.class, id).segredo = "alterado");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM historico_completo WHERE id = ?", Integer.class, id)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM historico_completo WHERE id = ? AND situacao = 'INATIVO'", Integer.class, id)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM information_schema.columns WHERE table_name = 'HISTORICO_COMPLETO' AND column_name = 'SEGREDO'", Integer.class)).isZero();
    }

    private EventoAuditoria evento() {
        return new EventoAuditoria(UUID.randomUUID(), Instant.now(), "APROVAR", "Solicitações", "SOLICITACAO", "1");
    }
}
