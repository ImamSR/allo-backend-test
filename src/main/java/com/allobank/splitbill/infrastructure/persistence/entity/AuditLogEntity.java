/** Purpose: JPA entity for append-only audit_logs table | Caller: AuditLogJpaRepository | Deps: Jakarta Persistence | Public API: AuditLogEntity getters | Side Effects: Maps audit_logs table. */
package com.allobank.splitbill.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_logs")
public class AuditLogEntity {

    @Id
    private UUID id;

    @Column(name = "request_id", nullable = false, length = 64)
    private String requestId;

    @Column(name = "actor_user_id")
    private UUID actorUserId;

    @Column(name = "group_id")
    private UUID groupId;

    @Column(nullable = false, length = 64)
    private String action;

    @Column(name = "resource_type", nullable = false, length = 32)
    private String resourceType;

    @Column(name = "resource_id")
    private UUID resourceId;

    @Column(nullable = false, length = 16)
    private String outcome;

    @Column(columnDefinition = "text")
    private String details;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AuditLogEntity() {}

    public AuditLogEntity(UUID id, String requestId, UUID actorUserId, UUID groupId, String action,
                          String resourceType, UUID resourceId, String outcome, String details, Instant createdAt) {
        this.id = id;
        this.requestId = requestId;
        this.actorUserId = actorUserId;
        this.groupId = groupId;
        this.action = action;
        this.resourceType = resourceType;
        this.resourceId = resourceId;
        this.outcome = outcome;
        this.details = details;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getRequestId() { return requestId; }
    public UUID getActorUserId() { return actorUserId; }
    public UUID getGroupId() { return groupId; }
    public String getAction() { return action; }
    public String getResourceType() { return resourceType; }
    public UUID getResourceId() { return resourceId; }
    public String getOutcome() { return outcome; }
    public String getDetails() { return details; }
    public Instant getCreatedAt() { return createdAt; }
}
