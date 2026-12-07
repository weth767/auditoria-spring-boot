package io.github.weth767.auditoria;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.jdbc.JdbcTemplateAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.ObjectProvider;

@AutoConfiguration(after = JdbcTemplateAutoConfiguration.class)
@EnableConfigurationProperties(ConfiguracaoAuditoria.class)
public class AutoconfiguracaoAuditoria {
    @Bean
    @ConditionalOnBean(JdbcTemplate.class)
    @ConditionalOnMissingBean(Auditoria.class)
    Auditoria auditoria(JdbcTemplate jdbc, ObjectProvider<ObjectMapper> json, ConfiguracaoAuditoria configuracao,
                        ObjectProvider<ProvedorContextoAuditoria> provedor) {
        CriadorTabelaAuditoria.criarSeNecessario(jdbc, configuracao);
        return new AuditoriaJdbc(jdbc, json.getIfAvailable(() -> new ObjectMapper().findAndRegisterModules()), configuracao,
                provedor.getIfAvailable());
    }

    @Bean
    @ConditionalOnMissingBean({JdbcTemplate.class, Auditoria.class})
    @ConditionalOnProperty(prefix = "auditoria", name = "criar-tabela", havingValue = "true", matchIfMissing = true)
    Object validarJdbcParaCriacaoTabelaAuditoria() {
        throw new IllegalStateException("Não foi possível criar a tabela de auditoria: nenhum JdbcTemplate está disponível. "
                + "Configure um DataSource e o driver JDBC do banco no serviço, ou configure auditoria.criar-tabela=false "
                + "e forneça uma implementação de Auditoria.");
    }
}
