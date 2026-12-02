/** Purpose: JPA entity for append-only expenses table | Caller: ExpenseJpaRepository | Deps: Jakarta Persistence | Public API: ExpenseEntity getters | Side Effects: Maps expenses table. */
package com.allobank.splitbill.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "expenses")
public class ExpenseEntity {

    @Id
    private UUID id;

    @Column(name = "group_id", nullable = false)
    private UUID groupId;

    @Column(name = "paid_by_participant_id", nullable = false)
    private UUID paidByParticipantId;

    @Column(name = "recorded_by_user_id", nullable = false)
    private UUID recordedByUserId;

    @Column(name = "request_id", nullable = false, length = 64)
    private String requestId;

    @Column(nullable = false, length = 255)
    private String description;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "split_type", nullable = false, length = 16)
    private String splitType;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(name = "completed_at", nullable = false)
    private Instant completedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ExpenseEntity() {}

    public ExpenseEntity(UUID id, UUID groupId, UUID paidByParticipantId, UUID recordedByUserId, String requestId,
                         String description, BigDecimal amount, String splitType, String status, Instant completedAt, Instant createdAt) {
        this.id = id;
        this.groupId = groupId;
        this.paidByParticipantId = paidByParticipantId;
        this.recordedByUserId = recordedByUserId;
        this.requestId = requestId;
        this.description = description;
        this.amount = amount;
        this.splitType = splitType;
        this.status = status;
        this.completedAt = completedAt;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getGroupId() { return groupId; }
    public UUID getPaidByParticipantId() { return paidByParticipantId; }
    public UUID getRecordedByUserId() { return recordedByUserId; }
    public String getRequestId() { return requestId; }
    public String getDescription() { return description; }
    public BigDecimal getAmount() { return amount; }
    public String getSplitType() { return splitType; }
    public String getStatus() { return status; }
    public Instant getCompletedAt() { return completedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
