/** Purpose: Spring Data JPA repo for idempotency_records | Caller: IdempotencyService | Deps: IdempotencyRecordEntity | Public API: findByUserIdAndIdempotencyKeyAndEndpoint | Side Effects: DB I/O. */
package com.allobank.splitbill.infrastructure.persistence.jpa;

import com.allobank.splitbill.infrastructure.persistence.entity.IdempotencyRecordEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdempotencyJpaRepository extends JpaRepository<IdempotencyRecordEntity, UUID> {
    Optional<IdempotencyRecordEntity> findByUserIdAndIdempotencyKeyAndEndpoint(UUID userId, String idempotencyKey, String endpoint);
}
