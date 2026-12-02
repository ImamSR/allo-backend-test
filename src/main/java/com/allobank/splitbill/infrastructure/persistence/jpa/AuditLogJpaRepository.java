/** Purpose: Spring Data JPA repo for audit_logs | Caller: AuditLogRepositoryAdapter | Deps: AuditLogEntity | Public API: findByGroupIdOrderByCreatedAtDesc | Side Effects: DB I/O. */
package com.allobank.splitbill.infrastructure.persistence.jpa;

import com.allobank.splitbill.infrastructure.persistence.entity.AuditLogEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogJpaRepository extends JpaRepository<AuditLogEntity, UUID> {
    List<AuditLogEntity> findByGroupIdOrderByCreatedAtDesc(UUID groupId);
}
