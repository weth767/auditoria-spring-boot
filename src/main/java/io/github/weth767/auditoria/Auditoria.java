package io.github.weth767.auditoria;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Contrato para o registro de eventos de auditoria. */
public interface Auditoria {
    void registrar(EventoAuditoria evento);

    @Transactional(propagation = Propagation.MANDATORY)
    default void registrar(String acao, String funcionalidade, String alvoTipo, String alvoId) {
        registrar(new EventoAuditoria(acao, funcionalidade, alvoTipo, alvoId));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    default void registrar(UUID id, Instant ocorridoEm, String acao, String funcionalidade,
                           String alvoTipo, String alvoId) {
        registrar(new EventoAuditoria(id, ocorridoEm, acao, funcionalidade, alvoTipo, alvoId));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    default void registrar(UUID id, String acao, String funcionalidade, String alvoTipo, String alvoId) {
        registrar(id, null, acao, funcionalidade, alvoTipo, alvoId);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    default void registrar(Instant ocorridoEm, String acao, String funcionalidade, String alvoTipo, String alvoId) {
        registrar(null, ocorridoEm, acao, funcionalidade, alvoTipo, alvoId);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    default void registrar(String acao, String funcionalidade, String alvoTipo, String alvoId,
                           String servico, String atorId, String correlacaoId,
                           Map<String, ?> estadoAnterior, Map<String, ?> estadoPosterior, Map<String, ?> contexto) {
        registrar(new EventoAuditoria(acao, funcionalidade, alvoTipo, alvoId, servico, atorId, correlacaoId,
                estadoAnterior, estadoPosterior, contexto));
    }
}
