package io.github.weth767.audit;

/** Optional context of the current operation. */
public record AuditContext(String userId, String ip) { }
