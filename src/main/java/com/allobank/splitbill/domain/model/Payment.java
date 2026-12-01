/** Purpose: Immutable Payment settlement entry with distinct-party guard | Caller: RecordPaymentUseCase | Deps: BillGroup, Money | Public API: create() | Side Effects: None. */
package com.allobank.splitbill.domain.model;

import com.allobank.splitbill.domain.exception.DomainException;
import com.allobank.splitbill.domain.exception.DomainException.ErrorCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record Payment(
        UUID id,
        UUID groupId,
        UUID fromParticipantId,
        UUID toParticipantId,
        UUID recordedByUserId,
        String requestId,
        BigDecimal amount,
        String note,
        String status,
        Instant completedAt,
        Instant createdAt
) {

    public static Payment create(
            BillGroup group,
            UUID fromParticipantId,
            UUID toParticipantId,
            UUID recordedByUserId,
            String requestId,
            BigDecimal rawAmount,
            String note,
            Instant now
    ) {
        group.requireParticipant(fromParticipantId);
        group.requireParticipant(toParticipantId);
        if (fromParticipantId.equals(toParticipantId)) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Payer and recipient must be different participants");
        }
        BigDecimal amount = Money.requirePositive(rawAmount, "amount");
        String cleanNote = (note == null || note.isBlank()) ? null : note.trim();

        return new Payment(
                UUID.randomUUID(),
                group.id(),
                fromParticipantId,
                toParticipantId,
                recordedByUserId,
                requestId,
                amount,
                cleanNote,
                "COMPLETED",
                now,
                now
        );
    }
}
