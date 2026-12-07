package io.github.weth767.auditoria;

/** Implementado pelo serviço consumidor para fornecer o contexto da operação atual. */
@FunctionalInterface
public interface ProvedorContextoAuditoria {
    ContextoAuditoria obterContexto();
}
