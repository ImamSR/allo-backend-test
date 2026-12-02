/** Purpose: Spring Data JPA repo for transaction_callbacks outbox | Caller: TransactionCallbackRepositoryAdapter | Deps: TransactionCallbackEntity | Public API: findByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc | Side Effects: DB I/O. */
package com.allobank.splitbill.infrastructure.persistence.jpa;

import com.allobank.splitbill.infrastructure.persistence.entity.TransactionCallbackEntity;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionCallbackJpaRepository extends JpaRepository<TransactionCallbackEntity, UUID> {
    List<TransactionCallbackEntity> findByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
            String status, Instant now, Pageable pageable);
}
