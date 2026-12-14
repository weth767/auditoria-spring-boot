package io.github.weth767.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuditTableCreatorTest {
    @Test
    void rejectsSqlInIdentifiersAndStoresPayloadsAsData() {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", ""));
        AuditProperties config = new AuditProperties();
        for (String invalid : new String[] {"audit_event; DROP TABLE audit_event", "audit_event--",
                "public.audit_event.extra", "audit_event/*x*/", "audit_event\nDROP", "\"audit_event\""}) {
            config.setTable(invalid);
            assertThatThrownBy(() -> AuditTableCreator.createIfNecessary(jdbc, config))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        config.setTable("audit_event");
        AuditTableCreator.createIfNecessary(jdbc, config);
        String payload = "x'); DROP TABLE audit_event; --";
        new JdbcAudit(jdbc, new ObjectMapper(), config).record(
                new AuditEvent(payload, payload, payload, payload, null, null, null,
                        Map.of("value", payload), null, null));
        assertThat(jdbc.queryForObject("SELECT action FROM audit_event", String.class)).isEqualTo(payload);
        assertThat(jdbc.queryForObject("SELECT before_state FROM audit_event", String.class)).contains(payload);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_event", Integer.class)).isEqualTo(1);
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void registraCausaDoDatabaseQuandoTabelaExistenteNaoTemColunasEsperadas(CapturedOutput output) {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.execute("CREATE TABLE audit_event (id UUID)");
        JdbcAudit audit = new JdbcAudit(jdbc, new ObjectMapper(), new AuditProperties());

        assertThatThrownBy(() -> audit.record(new AuditEvent(null, null, "ACAO_PRIVADA", null, null, null)))
                .isInstanceOf(org.springframework.jdbc.BadSqlGrammarException.class);
        assertThat(output.getOut()).contains("Failed to record an audit event", "audit_event", "SQLState=", "vendorCode=")
                .doesNotContain("ACAO_PRIVADA");
    }

    @Test
    void informaAusenciaDeJdbcTemplateQuandoCriactionEstaAtiva() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(AuditAutoConfiguration.class))
                .run(context -> assertThat(context.getStartupFailure())
                        .hasRootCauseInstanceOf(IllegalStateException.class)
                        .rootCause().hasMessageContaining("no JdbcTemplate is available"));
    }

    @Test
    void naoExigeJdbcTemplateQuandoCriactionEstaDesativada() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(AuditAutoConfiguration.class))
                .withPropertyValues("audit.create-table=false")
                .run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void informaPossiveisCausasQuandoCriactionFalha() {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:h2:mem:falha_criaction", "sa", ""));
        AuditProperties config = new AuditProperties();
        config.setTable("schema_inexistente.eventos");
        assertThatThrownBy(() -> AuditTableCreator.createIfNecessary(jdbc, config))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("schema_inexistente.eventos")
                .hasMessageContaining("CREATE permission")
                .hasCauseInstanceOf(org.springframework.dao.DataAccessException.class);
    }

    @ParameterizedTest
    @EnumSource(AuditProperties.Database.class)
    void criaTabelaGravaEventoEPreservaDadosAoReiniciar(AuditProperties.Database database) {
        String modo = database == AuditProperties.Database.MYSQL ? "MySQL" : "PostgreSQL";
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=" + modo + ";DB_CLOSE_DELAY=-1", "sa", ""));
        AuditProperties config = new AuditProperties();
        config.setDatabase(database);
        config.setTable("public.historico_eventos");
        AuditTableCreator.createIfNecessary(jdbc, config);
        JdbcAudit audit = new JdbcAudit(jdbc, new ObjectMapper(), config);
        UUID id = UUID.randomUUID();
        audit.record(new AuditEvent(id, Instant.now(), "APROVAR", null, null, null,
                null, null, null, null, Map.of("status", "aprovado"), null));
        AuditTableCreator.createIfNecessary(jdbc, config);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM public.historico_eventos", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT after_state FROM public.historico_eventos", String.class))
                .contains("aprovado");
    }

    @Test
    void permiteDesativarCriactionERejeitaNomeInvalido() {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:desativado", "sa", ""));
        AuditProperties config = new AuditProperties();
        config.setCreateTable(false);
        AuditTableCreator.createIfNecessary(jdbc, config);
        assertThatThrownBy(() -> jdbc.queryForObject("SELECT count(*) FROM audit_event", Integer.class))
                .isInstanceOf(org.springframework.jdbc.BadSqlGrammarException.class);
        config.setTable("eventos; DROP TABLE usuarios");
        assertThatThrownBy(() -> AuditTableCreator.createIfNecessary(jdbc, config))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
