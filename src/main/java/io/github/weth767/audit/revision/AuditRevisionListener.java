package io.github.weth767.audit.revision;

import io.github.weth767.audit.AuditContext;
import io.github.weth767.audit.AuditContextProvider;
import org.hibernate.envers.RevisionListener;
import org.springframework.beans.factory.ObjectProvider;

public class AuditRevisionListener implements RevisionListener {
    private final ObjectProvider<AuditContextProvider> provider;

    public AuditRevisionListener(ObjectProvider<AuditContextProvider> provider) {
        this.provider = provider;
    }

    @Override
    public void newRevision(Object revision) {
        AuditContextProvider source = provider.getIfAvailable();
        AuditContext context = source == null ? null : source.getContext();
        if (context != null) {
            AuditRevision entity = (AuditRevision) revision;
            entity.setUserId(context.userId());
            entity.setIp(context.ip());
        }
    }
}
