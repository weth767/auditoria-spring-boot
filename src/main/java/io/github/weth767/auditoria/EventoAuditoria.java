package io.github.weth767.auditoria;

import java.time.Instant;
import java.util.UUID;
import java.util.Map;

/** Contrato inicial de um evento de auditoria. */
public record EventoAuditoria(
        UUID id,
        Instant ocorridoEm,
        String acao,
        String funcionalidade,
        String alvoTipo,
        String alvoId,
        String servico,
        String atorId,
        String correlacaoId,
        Map<String, ?> estadoAnterior,
        Map<String, ?> estadoPosterior,
        Map<String, ?> contexto,
        String ip
) {
    public EventoAuditoria {
        if (id == null) id = UUID.randomUUID();
        if (ocorridoEm == null) ocorridoEm = Instant.now();
    }

    public EventoAuditoria(UUID id, Instant ocorridoEm, String acao, String funcionalidade,
                           String alvoTipo, String alvoId, String servico, String atorId, String correlacaoId,
                           Map<String, ?> estadoAnterior, Map<String, ?> estadoPosterior, Map<String, ?> contexto) {
        this(id, ocorridoEm, acao, funcionalidade, alvoTipo, alvoId, servico, atorId, correlacaoId,
                estadoAnterior, estadoPosterior, contexto, null);
    }

    public EventoAuditoria(String acao, String funcionalidade, String alvoTipo, String alvoId) {
        this(null, null, acao, funcionalidade, alvoTipo, alvoId);
    }

    public EventoAuditoria(String acao, String funcionalidade, String alvoTipo, String alvoId,
                           String servico, String atorId, String correlacaoId,
                           Map<String, ?> estadoAnterior, Map<String, ?> estadoPosterior, Map<String, ?> contexto) {
        this(null, null, acao, funcionalidade, alvoTipo, alvoId, servico, atorId, correlacaoId,
                estadoAnterior, estadoPosterior, contexto);
    }

    public EventoAuditoria(UUID id, Instant ocorridoEm, String acao, String funcionalidade,
                           String alvoTipo, String alvoId) {
        this(id, ocorridoEm, acao, funcionalidade, alvoTipo, alvoId, null, null, null, null, null, null);
    }
}
