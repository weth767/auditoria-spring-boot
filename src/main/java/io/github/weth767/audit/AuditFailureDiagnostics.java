package io.github.weth767.audit;

import java.sql.SQLException;

/** Extracts diagnostic codes without copying driver messages or event data to logs. */
final class AuditFailureDiagnostics {
    private AuditFailureDiagnostics() { }

    static String sql(Throwable error) {
        Throwable current = error;
        for (int depth = 0; current != null && depth < 20; depth++, current = current.getCause()) {
            if (current instanceof SQLException sql) {
                String state = sql.getSQLState();
                if (state == null || !state.matches("[A-Za-z0-9]{5}")) state = "unknown";
                return "SQLState=" + state + ", vendorCode=" + sql.getErrorCode();
            }
        }
        return "exception=" + error.getClass().getSimpleName();
    }
}
