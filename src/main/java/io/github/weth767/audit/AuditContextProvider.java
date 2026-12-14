package io.github.weth767.audit;

/** Supplies the context of the current operation. */
@FunctionalInterface
public interface AuditContextProvider {
    AuditContext getContext();
}
