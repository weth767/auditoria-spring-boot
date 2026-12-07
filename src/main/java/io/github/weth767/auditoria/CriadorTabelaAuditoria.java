package io.github.weth767.auditoria;

import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DataAccessException;

/** Cria a tabela de eventos sem alterar tabelas existentes. */
final class CriadorTabelaAuditoria {
    private static final Logger LOG = LoggerFactory.getLogger(CriadorTabelaAuditoria.class);
    private CriadorTabelaAuditoria() { }

    static void criarSeNecessario(JdbcTemplate jdbc, ConfiguracaoAuditoria config) {
        String tabela = config.nomeTabelaValidado();
        ConfiguracaoAuditoria.Banco banco = Objects.requireNonNull(config.getBanco(), "Banco de auditoria obrigatório");
        if (!config.isCriarTabela()) return;
        String id = banco == ConfiguracaoAuditoria.Banco.MYSQL ? "CHAR(36)" : "UUID";
        String instante = banco == ConfiguracaoAuditoria.Banco.MYSQL ? "DATETIME(6)" : "TIMESTAMP WITH TIME ZONE";
        String texto = banco == ConfiguracaoAuditoria.Banco.MYSQL ? "LONGTEXT" : "TEXT";
        try {
            jdbc.execute("CREATE TABLE IF NOT EXISTS " + tabela + " ("
                + "id " + id + " PRIMARY KEY, ocorrido_em " + instante + " NOT NULL, "
                + "acao VARCHAR(255) NOT NULL, funcionalidade VARCHAR(255), alvo_tipo VARCHAR(255), "
                + "alvo_id VARCHAR(255), servico VARCHAR(255), ator_id VARCHAR(255), ip VARCHAR(45), correlacao_id VARCHAR(255), "
                + "estado_anterior " + texto + ", estado_posterior " + texto + ", contexto " + texto + ")"
                + (banco == ConfiguracaoAuditoria.Banco.MYSQL ? " ENGINE=InnoDB" : ""));
        } catch (DataAccessException e) {
            LOG.error("Falha ao criar a tabela de auditoria '{}'. Verifique a causa do banco, a conexão, o schema e as permissões.", tabela, e);
            throw new IllegalStateException("Não foi possível criar a tabela de auditoria '" + tabela
                    + "'. Verifique a conexão, o banco configurado em auditoria.banco, a existência do schema "
                    + "e a permissão CREATE do usuário. Para gerenciar a tabela externamente, configure "
                    + "auditoria.criar-tabela=false e crie a tabela antes de registrar eventos.", e);
        }
    }
}
