package io.github.weth767.auditoria.revisao;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.envers.RevisionEntity;
import org.hibernate.envers.RevisionNumber;
import org.hibernate.envers.RevisionTimestamp;

@Entity
@Table(name = "revisao_auditoria")
@RevisionEntity(OuvinteRevisaoAuditoria.class)
public class RevisaoAuditoria {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @RevisionNumber
    private int id;

    @RevisionTimestamp
    private long instante;

    @Column(name = "usuario_id")
    private String usuarioId;

    @Column(length = 45)
    private String ip;

    public int getId() { return id; }
    public long getInstante() { return instante; }
    public String getUsuarioId() { return usuarioId; }
    public String getIp() { return ip; }
    void setUsuarioId(String usuarioId) { this.usuarioId = usuarioId; }
    void setIp(String ip) { this.ip = ip; }
}
