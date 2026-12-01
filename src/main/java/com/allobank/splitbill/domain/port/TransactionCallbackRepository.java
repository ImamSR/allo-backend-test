/** Purpose: Transactional callback outbox port | Caller: Transaction use cases, CallbackDispatcher | Deps: None | Public API: TransactionCallback, enqueue, findDuePending, markDelivered, markRetryOrFailed | Side Effects: None (interface). */
package com.allobank.splitbill.domain.port;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface TransactionCallbackRepository {

    record TransactionCallback(
            UUID id,
            UUID groupId,
            UUID transactionId,
            String eventType,
            String targetUrl,
            String payload,
            String status,
            int attemptCount,
            Integer lastHttpStatus,
            String lastError,
            Instant nextRetryAt,
            Instant createdAt,
            Instant deliveredAt
    ) {}

    TransactionCallback enqueue(TransactionCallback callback);

    List<TransactionCallback> findDuePending(Instant now, int limit);

    void markDelivered(UUID callbackId, int attemptCount, int httpStatus, Instant deliveredAt);

    void markRetryOrFailed(UUID callbackId, int attemptCount, String status, Integer httpStatus, String error, Instant nextRetryAt);
}
