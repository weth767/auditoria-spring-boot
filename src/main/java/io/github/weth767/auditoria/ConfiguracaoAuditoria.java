package io.github.weth767.auditoria;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "auditoria")
public class ConfiguracaoAuditoria {
    private String tabela = "evento_auditoria";
    private Banco banco = Banco.POSTGRESQL;
    private boolean criarTabela = true;

    public enum Banco { POSTGRESQL, MYSQL }

    public String getTabela() {
        return tabela;
    }

    public void setTabela(String tabela) {
        this.tabela = tabela;
    }

    public Banco getBanco() { return banco; }
    public void setBanco(Banco banco) { this.banco = banco; }
    public boolean isCriarTabela() { return criarTabela; }
    public void setCriarTabela(boolean criarTabela) { this.criarTabela = criarTabela; }

    String nomeTabelaValidado() {
        if (tabela == null || !tabela.matches("[a-z_][a-z0-9_]*(\\.[a-z_][a-z0-9_]*)?")) {
            throw new IllegalArgumentException("Tabela de auditoria inválida: use identificadores minúsculos, opcionalmente precedidos pelo schema");
        }
        return tabela;
    }
}
