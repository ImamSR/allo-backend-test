/** Purpose: JPA entity for append-only payments table | Caller: PaymentJpaRepository | Deps: Jakarta Persistence | Public API: PaymentEntity getters | Side Effects: Maps payments table. */
package com.allobank.splitbill.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payments")
public class PaymentEntity {

    @Id
    private UUID id;

    @Column(name = "group_id", nullable = false)
    private UUID groupId;

    @Column(name = "from_participant_id", nullable = false)
    private UUID fromParticipantId;

    @Column(name = "to_participant_id", nullable = false)
    private UUID toParticipantId;

    @Column(name = "recorded_by_user_id", nullable = false)
    private UUID recordedByUserId;

    @Column(name = "request_id", nullable = false, length = 64)
    private String requestId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(length = 255)
    private String note;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(name = "completed_at", nullable = false)
    private Instant completedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PaymentEntity() {}

    public PaymentEntity(UUID id, UUID groupId, UUID fromParticipantId, UUID toParticipantId, UUID recordedByUserId,
                         String requestId, BigDecimal amount, String note, String status, Instant completedAt, Instant createdAt) {
        this.id = id;
        this.groupId = groupId;
        this.fromParticipantId = fromParticipantId;
        this.toParticipantId = toParticipantId;
        this.recordedByUserId = recordedByUserId;
        this.requestId = requestId;
        this.amount = amount;
        this.note = note;
        this.status = status;
        this.completedAt = completedAt;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getGroupId() { return groupId; }
    public UUID getFromParticipantId() { return fromParticipantId; }
    public UUID getToParticipantId() { return toParticipantId; }
    public UUID getRecordedByUserId() { return recordedByUserId; }
    public String getRequestId() { return requestId; }
    public BigDecimal getAmount() { return amount; }
    public String getNote() { return note; }
    public String getStatus() { return status; }
    public Instant getCompletedAt() { return completedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
