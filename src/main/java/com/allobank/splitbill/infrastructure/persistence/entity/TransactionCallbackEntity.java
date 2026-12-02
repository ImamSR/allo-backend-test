/** Purpose: JPA entity for transaction_callbacks outbox table | Caller: TransactionCallbackJpaRepository | Deps: Jakarta Persistence | Public API: Getters and delivery state setters | Side Effects: Maps transaction_callbacks table. */
package com.allobank.splitbill.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transaction_callbacks")
public class TransactionCallbackEntity {

    @Id
    private UUID id;

    @Column(name = "group_id", nullable = false)
    private UUID groupId;

    @Column(name = "transaction_id", nullable = false)
    private UUID transactionId;

    @Column(name = "event_type", nullable = false, length = 32)
    private String eventType;

    @Column(name = "target_url", nullable = false, length = 512)
    private String targetUrl;

    @Column(nullable = false, columnDefinition = "text")
    private String payload;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(name = "attempt_count", nullable = false)
    private short attemptCount;

    @Column(name = "last_http_status")
    private Short lastHttpStatus;

    @Column(name = "last_error", length = 255)
    private String lastError;

    @Column(name = "next_retry_at", nullable = false)
    private Instant nextRetryAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    protected TransactionCallbackEntity() {}

    public TransactionCallbackEntity(UUID id, UUID groupId, UUID transactionId, String eventType, String targetUrl,
                                     String payload, String status, short attemptCount, Integer lastHttpStatus,
                                     String lastError, Instant nextRetryAt, Instant createdAt, Instant deliveredAt) {
        this.id = id;
        this.groupId = groupId;
        this.transactionId = transactionId;
        this.eventType = eventType;
        this.targetUrl = targetUrl;
        this.payload = payload;
        this.status = status;
        this.attemptCount = attemptCount;
        this.lastHttpStatus = lastHttpStatus == null ? null : lastHttpStatus.shortValue();
        this.lastError = lastError;
        this.nextRetryAt = nextRetryAt;
        this.createdAt = createdAt;
        this.deliveredAt = deliveredAt;
    }

    public UUID getId() { return id; }
    public UUID getGroupId() { return groupId; }
    public UUID getTransactionId() { return transactionId; }
    public String getEventType() { return eventType; }
    public String getTargetUrl() { return targetUrl; }
    public String getPayload() { return payload; }
    public String getStatus() { return status; }
    public short getAttemptCount() { return attemptCount; }
    public Short getLastHttpStatus() { return lastHttpStatus; }
    public String getLastError() { return lastError; }
    public Instant getNextRetryAt() { return nextRetryAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDeliveredAt() { return deliveredAt; }

    public void markDelivered(int attempts, int httpStatus, Instant deliveredAt) {
        this.attemptCount = (short) attempts;
        this.status = "DELIVERED";
        this.lastHttpStatus = (short) httpStatus;
        this.lastError = null;
        this.deliveredAt = deliveredAt;
    }

    public void markRetryOrFailed(int attempts, String status, Integer httpStatus, String error, Instant nextRetryAt) {
        this.attemptCount = (short) attempts;
        this.status = status;
        this.lastHttpStatus = httpStatus == null ? null : httpStatus.shortValue();
        this.lastError = error == null ? null : (error.length() > 255 ? error.substring(0, 255) : error);
        this.nextRetryAt = nextRetryAt;
    }
}
