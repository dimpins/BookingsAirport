package ru.airline.booking.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "audit_log")
public class AuditEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    private Integer userId;
    private String action;
    private String entityType;
    private Integer entityId;
    private LocalDateTime createdAt;

    protected AuditEntry() {}

    public AuditEntry(Integer userId, String action, String entityType, Integer entityId, LocalDateTime createdAt) {
        this.userId = userId;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.createdAt = createdAt;
    }

    public Integer getId() { return id; }
    public Integer getUserId() { return userId; }
    public String getAction() { return action; }
    public String getEntityType() { return entityType; }
    public Integer getEntityId() { return entityId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
