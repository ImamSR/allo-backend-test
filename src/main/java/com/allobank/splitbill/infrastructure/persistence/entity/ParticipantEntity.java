/** Purpose: JPA entity for participants table | Caller: ParticipantJpaRepository | Deps: Jakarta Persistence | Public API: ParticipantEntity getters | Side Effects: Maps participants table. */
package com.allobank.splitbill.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "participants")
public class ParticipantEntity {

    @Id
    private UUID id;

    @Column(name = "group_id", nullable = false)
    private UUID groupId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ParticipantEntity() {}

    public ParticipantEntity(UUID id, UUID groupId, String name, Instant createdAt) {
        this.id = id;
        this.groupId = groupId;
        this.name = name;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getGroupId() { return groupId; }
    public String getName() { return name; }
    public Instant getCreatedAt() { return createdAt; }
}
