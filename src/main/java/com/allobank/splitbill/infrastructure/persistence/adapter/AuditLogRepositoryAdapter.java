/** Purpose: Append-only AuditLogRepository JPA adapter | Caller: Use cases | Deps: AuditLogJpaRepository, EntityManager | Public API: append, findByGroup | Side Effects: Postgres INSERT/SELECT. */
package com.allobank.splitbill.infrastructure.persistence.adapter;

import com.allobank.splitbill.domain.port.AuditLogRepository;
import com.allobank.splitbill.infrastructure.persistence.entity.AuditLogEntity;
import com.allobank.splitbill.infrastructure.persistence.jpa.AuditLogJpaRepository;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class AuditLogRepositoryAdapter implements AuditLogRepository {

    private final AuditLogJpaRepository jpa;
    private final EntityManager em;

    public AuditLogRepositoryAdapter(AuditLogJpaRepository jpa, EntityManager em) {
        this.jpa = jpa;
        this.em = em;
    }

    @Override
    public void append(AuditEntry entry) {
        em.persist(new AuditLogEntity(
                entry.id(), entry.requestId(), entry.actorUserId(), entry.groupId(),
                entry.action(), entry.resourceType(), entry.resourceId(),
                entry.outcome(), entry.details(), entry.createdAt()));
        em.flush();
    }

    @Override
    public List<AuditEntry> findByGroup(UUID groupId) {
        return jpa.findByGroupIdOrderByCreatedAtDesc(groupId).stream()
                .map(e -> new AuditEntry(e.getId(), e.getRequestId(), e.getActorUserId(), e.getGroupId(),
                        e.getAction(), e.getResourceType(), e.getResourceId(),
                        e.getOutcome(), e.getDetails(), e.getCreatedAt()))
                .toList();
    }
}
