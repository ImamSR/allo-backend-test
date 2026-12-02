/** Purpose: TransactionCallbackRepository JPA adapter | Caller: Use cases, CallbackDispatcher | Deps: TransactionCallbackJpaRepository | Public API: enqueue, findDuePending, markDelivered, markRetryOrFailed | Side Effects: Postgres I/O. */
package com.allobank.splitbill.infrastructure.persistence.adapter;

import com.allobank.splitbill.domain.port.TransactionCallbackRepository;
import com.allobank.splitbill.infrastructure.persistence.entity.TransactionCallbackEntity;
import com.allobank.splitbill.infrastructure.persistence.jpa.TransactionCallbackJpaRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class TransactionCallbackRepositoryAdapter implements TransactionCallbackRepository {

    private final TransactionCallbackJpaRepository jpa;
    private final EntityManager em;

    public TransactionCallbackRepositoryAdapter(TransactionCallbackJpaRepository jpa, EntityManager em) {
        this.jpa = jpa;
        this.em = em;
    }

    @Override
    public TransactionCallback enqueue(TransactionCallback cb) {
        em.persist(new TransactionCallbackEntity(
                cb.id(), cb.groupId(), cb.transactionId(), cb.eventType(), cb.targetUrl(),
                cb.payload(), cb.status(), (short) cb.attemptCount(), cb.lastHttpStatus(),
                cb.lastError(), cb.nextRetryAt(), cb.createdAt(), cb.deliveredAt()));
        em.flush();
        return cb;
    }

    @Override
    public List<TransactionCallback> findDuePending(Instant now, int limit) {
        return jpa.findByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc("PENDING", now, PageRequest.of(0, limit))
                .stream()
                .map(TransactionCallbackRepositoryAdapter::toDomain)
                .toList();
    }

    @Override
    @Transactional
    public void markDelivered(UUID callbackId, int attemptCount, int httpStatus, Instant deliveredAt) {
        jpa.findById(callbackId).ifPresent(e -> e.markDelivered(attemptCount, httpStatus, deliveredAt));
    }

    @Override
    @Transactional
    public void markRetryOrFailed(UUID callbackId, int attemptCount, String status, Integer httpStatus, String error, Instant nextRetryAt) {
        jpa.findById(callbackId).ifPresent(e -> e.markRetryOrFailed(attemptCount, status, httpStatus, error, nextRetryAt));
    }

    private static TransactionCallback toDomain(TransactionCallbackEntity e) {
        return new TransactionCallback(
                e.getId(), e.getGroupId(), e.getTransactionId(), e.getEventType(), e.getTargetUrl(),
                e.getPayload(), e.getStatus(), e.getAttemptCount(),
                e.getLastHttpStatus() == null ? null : e.getLastHttpStatus().intValue(),
                e.getLastError(), e.getNextRetryAt(), e.getCreatedAt(), e.getDeliveredAt());
    }
}
