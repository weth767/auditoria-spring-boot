package io.github.weth767.audit.revision;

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
@Table(name = "audit_revision")
@RevisionEntity(AuditRevisionListener.class)
public class AuditRevision {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @RevisionNumber
    private int id;

    @RevisionTimestamp
    @Column(name = "revision_timestamp")
    private long timestamp;

    @Column(name = "user_id")
    private String userId;

    @Column(length = 45)
    private String ip;

    public int getId() { return id; }
    public long getTimestamp() { return timestamp; }
    public String getUserId() { return userId; }
    public String getIp() { return ip; }
    void setUserId(String userId) { this.userId = userId; }
    void setIp(String ip) { this.ip = ip; }
}
