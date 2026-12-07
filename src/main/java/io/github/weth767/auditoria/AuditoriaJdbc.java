package io.github.weth767.auditoria;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Persiste eventos na mesma transação JDBC da operação de negócio. */
public class AuditoriaJdbc implements Auditoria {
    private static final Logger LOG = LoggerFactory.getLogger(AuditoriaJdbc.class);
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final String tabela;
    private final ConfiguracaoAuditoria.Banco banco;
    private final ProvedorContextoAuditoria provedor;

    public AuditoriaJdbc(JdbcTemplate jdbc, ObjectMapper json, ConfiguracaoAuditoria configuracao) {
        this(jdbc, json, configuracao, null);
    }

    public AuditoriaJdbc(JdbcTemplate jdbc, ObjectMapper json, ConfiguracaoAuditoria configuracao,
                         ProvedorContextoAuditoria provedor) {
        this.jdbc = jdbc;
        this.json = json;
        this.tabela = configuracao.nomeTabelaValidado();
        this.banco = Objects.requireNonNull(configuracao.getBanco(), "Banco de auditoria obrigatório");
        this.provedor = provedor;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(EventoAuditoria evento) {
        Objects.requireNonNull(evento, "Evento obrigatório");
        Objects.requireNonNull(evento.id(), "ID obrigatório");
        Objects.requireNonNull(evento.ocorridoEm(), "Instante obrigatório");
        if (evento.acao() == null || evento.acao().isBlank()) {
            throw new IllegalArgumentException("Ação obrigatória");
        }
        ContextoAuditoria atual = provedor == null || (evento.atorId() != null && evento.ip() != null)
                ? null : provedor.obterContexto();
        String ator = evento.atorId() != null ? evento.atorId() : atual == null ? null : atual.usuarioId();
        String ip = evento.ip() != null ? evento.ip() : atual == null ? null : atual.ip();
        try {
            jdbc.update("INSERT INTO " + tabela + " (id, ocorrido_em, acao, funcionalidade, alvo_tipo, alvo_id, servico, ator_id, ip, correlacao_id, estado_anterior, estado_posterior, contexto) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                banco == ConfiguracaoAuditoria.Banco.MYSQL ? evento.id().toString() : evento.id(), Timestamp.from(evento.ocorridoEm()), evento.acao(), evento.funcionalidade(),
                evento.alvoTipo(), evento.alvoId(), evento.servico(), ator, ip, evento.correlacaoId(),
                serializar(evento.estadoAnterior()), serializar(evento.estadoPosterior()), serializar(evento.contexto()));
        } catch (DataAccessException e) {
            LOG.error("Falha ao registrar evento de auditoria na tabela '{}'. Verifique a causa do banco, a existência da tabela e suas colunas.", tabela, e);
            throw e;
        }
    }

    private String serializar(Object valor) {
        if (valor == null) return null;
        try {
            return json.writeValueAsString(valor);
        } catch (JsonProcessingException e) {
            LOG.error("Falha ao serializar dados de um evento de auditoria para a tabela '{}'.", tabela);
            throw new IllegalArgumentException("Não foi possível serializar os dados de auditoria", e);
        }
    }
}
