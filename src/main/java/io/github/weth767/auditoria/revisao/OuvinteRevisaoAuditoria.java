package io.github.weth767.auditoria.revisao;

import io.github.weth767.auditoria.ContextoAuditoria;
import io.github.weth767.auditoria.ProvedorContextoAuditoria;
import org.hibernate.envers.RevisionListener;
import org.springframework.beans.factory.ObjectProvider;

public class OuvinteRevisaoAuditoria implements RevisionListener {
    private final ObjectProvider<ProvedorContextoAuditoria> provedor;

    public OuvinteRevisaoAuditoria(ObjectProvider<ProvedorContextoAuditoria> provedor) {
        this.provedor = provedor;
    }

    @Override
    public void newRevision(Object revisao) {
        ProvedorContextoAuditoria fonte = provedor.getIfAvailable();
        ContextoAuditoria contexto = fonte == null ? null : fonte.obterContexto();
        if (contexto != null) {
            RevisaoAuditoria entidade = (RevisaoAuditoria) revisao;
            entidade.setUsuarioId(contexto.usuarioId());
            entidade.setIp(contexto.ip());
        }
    }
}
