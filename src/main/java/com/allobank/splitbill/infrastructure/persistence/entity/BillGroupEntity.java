/** Purpose: JPA entity for bill_groups table | Caller: BillGroupJpaRepository | Deps: Jakarta Persistence | Public API: BillGroupEntity getters | Side Effects: Maps bill_groups table. */
package com.allobank.splitbill.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "bill_groups")
public class BillGroupEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(nullable = false, length = 120)
    private String name;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 3, columnDefinition = "char(3)")
    private String currency;

    @Column(name = "callback_url", length = 512)
    private String callbackUrl;

    @Column(name = "callback_secret_ref", length = 128)
    private String callbackSecretRef;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected BillGroupEntity() {}

    public BillGroupEntity(UUID id, UUID ownerId, String name, String currency, String callbackUrl, String callbackSecretRef, Instant createdAt) {
        this.id = id;
        this.ownerId = ownerId;
        this.name = name;
        this.currency = currency;
        this.callbackUrl = callbackUrl;
        this.callbackSecretRef = callbackSecretRef;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getOwnerId() { return ownerId; }
    public String getName() { return name; }
    public String getCurrency() { return currency; }
    public String getCallbackUrl() { return callbackUrl; }
    public String getCallbackSecretRef() { return callbackSecretRef; }
    public Instant getCreatedAt() { return createdAt; }
}
