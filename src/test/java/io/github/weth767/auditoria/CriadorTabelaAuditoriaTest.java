package io.github.weth767.auditoria;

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

class CriadorTabelaAuditoriaTest {
    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void registraCausaDoBancoQuandoTabelaExistenteNaoTemColunasEsperadas(CapturedOutput output) {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.execute("CREATE TABLE evento_auditoria (id UUID)");
        AuditoriaJdbc auditoria = new AuditoriaJdbc(jdbc, new ObjectMapper(), new ConfiguracaoAuditoria());

        assertThatThrownBy(() -> auditoria.registrar(new EventoAuditoria(null, null, "ACAO_PRIVADA", null, null, null)))
                .isInstanceOf(org.springframework.jdbc.BadSqlGrammarException.class);
        assertThat(output.getOut()).contains("Falha ao registrar evento de auditoria", "evento_auditoria", "Caused by:")
                .doesNotContain("ACAO_PRIVADA");
    }

    @Test
    void informaAusenciaDeJdbcTemplateQuandoCriacaoEstaAtiva() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(AutoconfiguracaoAuditoria.class))
                .run(context -> assertThat(context.getStartupFailure())
                        .hasRootCauseInstanceOf(IllegalStateException.class)
                        .rootCause().hasMessageContaining("nenhum JdbcTemplate está disponível"));
    }

    @Test
    void naoExigeJdbcTemplateQuandoCriacaoEstaDesativada() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(AutoconfiguracaoAuditoria.class))
                .withPropertyValues("auditoria.criar-tabela=false")
                .run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void informaPossiveisCausasQuandoCriacaoFalha() {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:h2:mem:falha_criacao", "sa", ""));
        ConfiguracaoAuditoria config = new ConfiguracaoAuditoria();
        config.setTabela("schema_inexistente.eventos");
        assertThatThrownBy(() -> CriadorTabelaAuditoria.criarSeNecessario(jdbc, config))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("schema_inexistente.eventos")
                .hasMessageContaining("permissão CREATE")
                .hasCauseInstanceOf(org.springframework.dao.DataAccessException.class);
    }

    @ParameterizedTest
    @EnumSource(ConfiguracaoAuditoria.Banco.class)
    void criaTabelaGravaEventoEPreservaDadosAoReiniciar(ConfiguracaoAuditoria.Banco banco) {
        String modo = banco == ConfiguracaoAuditoria.Banco.MYSQL ? "MySQL" : "PostgreSQL";
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=" + modo + ";DB_CLOSE_DELAY=-1", "sa", ""));
        ConfiguracaoAuditoria config = new ConfiguracaoAuditoria();
        config.setBanco(banco);
        config.setTabela("public.historico_eventos");
        CriadorTabelaAuditoria.criarSeNecessario(jdbc, config);
        AuditoriaJdbc auditoria = new AuditoriaJdbc(jdbc, new ObjectMapper(), config);
        UUID id = UUID.randomUUID();
        auditoria.registrar(new EventoAuditoria(id, Instant.now(), "APROVAR", null, null, null,
                null, null, null, null, Map.of("status", "aprovado"), null));
        CriadorTabelaAuditoria.criarSeNecessario(jdbc, config);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM public.historico_eventos", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT estado_posterior FROM public.historico_eventos", String.class))
                .contains("aprovado");
    }

    @Test
    void permiteDesativarCriacaoERejeitaNomeInvalido() {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:desativado", "sa", ""));
        ConfiguracaoAuditoria config = new ConfiguracaoAuditoria();
        config.setCriarTabela(false);
        CriadorTabelaAuditoria.criarSeNecessario(jdbc, config);
        assertThatThrownBy(() -> jdbc.queryForObject("SELECT count(*) FROM evento_auditoria", Integer.class))
                .isInstanceOf(org.springframework.jdbc.BadSqlGrammarException.class);
        config.setTabela("eventos; DROP TABLE usuarios");
        assertThatThrownBy(() -> CriadorTabelaAuditoria.criarSeNecessario(jdbc, config))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
