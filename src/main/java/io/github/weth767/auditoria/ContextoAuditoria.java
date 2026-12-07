package io.github.weth767.auditoria;

/** Dados opcionais da operação atual. O IP não identifica uma pessoa. */
public record ContextoAuditoria(String usuarioId, String ip) { }
