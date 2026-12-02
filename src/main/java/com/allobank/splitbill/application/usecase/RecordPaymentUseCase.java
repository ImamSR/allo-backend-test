/** Purpose: Record debt payment with overpayment guard, audit log, and outbox callback | Caller: BillGroupController | Deps: BillGroupRepository, LedgerRepository, SettlementCalculator, TransactionCallbackRepository | Public API: execute() | Side Effects: Postgres INSERT & post-commit async callback. */
package com.allobank.splitbill.application.usecase;

import com.allobank.splitbill.domain.exception.DomainException;
import com.allobank.splitbill.domain.exception.DomainException.ErrorCode;
import com.allobank.splitbill.domain.model.BillGroup;
import com.allobank.splitbill.domain.model.Money;
import com.allobank.splitbill.domain.model.Payment;
import com.allobank.splitbill.domain.port.AuditLogRepository;
import com.allobank.splitbill.domain.port.AuditLogRepository.AuditEntry;
import com.allobank.splitbill.domain.port.BillGroupRepository;
import com.allobank.splitbill.domain.port.LedgerRepository;
import com.allobank.splitbill.domain.port.TransactionCallbackRepository;
import com.allobank.splitbill.domain.port.TransactionCallbackRepository.TransactionCallback;
import com.allobank.splitbill.infrastructure.callback.TransactionCallbackDispatcher;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class RecordPaymentUseCase {

    private final BillGroupRepository groupRepo;
    private final LedgerRepository ledgerRepo;
    private final TransactionCallbackRepository callbackRepo;
    private final AuditLogRepository auditRepo;
    private final TransactionCallbackDispatcher callbackDispatcher;
    private final ObjectMapper objectMapper;

    public record Command(
            UUID actorUserId,
            UUID groupId,
            UUID fromParticipantId,
            UUID toParticipantId,
            BigDecimal amount,
            String note,
            String requestId
    ) {}

    public record Result(Payment payment, String currency) {}

    public RecordPaymentUseCase(BillGroupRepository groupRepo, LedgerRepository ledgerRepo,
                                TransactionCallbackRepository callbackRepo, AuditLogRepository auditRepo,
                                TransactionCallbackDispatcher callbackDispatcher, ObjectMapper objectMapper) {
        this.groupRepo = groupRepo;
        this.ledgerRepo = ledgerRepo;
        this.callbackRepo = callbackRepo;
        this.auditRepo = auditRepo;
        this.callbackDispatcher = callbackDispatcher;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Result execute(Command cmd) {
        BillGroup group = groupRepo.findById(cmd.groupId())
                .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Bill group not found"));
        group.assertOwnedBy(cmd.actorUserId());

        Instant now = Instant.now();
        Payment payment = Payment.create(group, cmd.fromParticipantId(), cmd.toParticipantId(),
                cmd.actorUserId(), cmd.requestId(), cmd.amount(), cmd.note(), now);

        // Guard against overpaying beyond current net debt
        BigDecimal paid = ledgerRepo.sumPaidByParticipant(group.id()).getOrDefault(cmd.fromParticipantId(), BigDecimal.ZERO);
        BigDecimal share = ledgerRepo.sumShareByParticipant(group.id()).getOrDefault(cmd.fromParticipantId(), BigDecimal.ZERO);
        BigDecimal settledPaid = ledgerRepo.sumSettledPaidByParticipant(group.id()).getOrDefault(cmd.fromParticipantId(), BigDecimal.ZERO);
        BigDecimal settledReceived = ledgerRepo.sumSettledReceivedByParticipant(group.id()).getOrDefault(cmd.fromParticipantId(), BigDecimal.ZERO);
        BigDecimal netBalance = paid.subtract(share).add(settledPaid).subtract(settledReceived).setScale(Money.SCALE, Money.ROUNDING);

        if (netBalance.compareTo(BigDecimal.ZERO) >= 0) {
            throw new DomainException(ErrorCode.OVERPAYMENT, "Participant has no outstanding debt to settle");
        }
        BigDecimal totalOwed = netBalance.abs();
        if (payment.amount().compareTo(totalOwed) > 0) {
            throw new DomainException(ErrorCode.OVERPAYMENT,
                    "Payment (" + payment.amount().toPlainString() + ") exceeds participant's total owed (" + totalOwed.toPlainString() + ")");
        }

        ledgerRepo.savePayment(payment);

        auditRepo.append(new AuditEntry(UUID.randomUUID(), cmd.requestId(), cmd.actorUserId(), group.id(),
                "PAYMENT_RECORDED", "PAYMENT", payment.id(), "SUCCESS",
                "amount=" + payment.amount().toPlainString() + " " + group.currency(), now));

        if (group.callbackUrl() != null && !group.callbackUrl().isBlank()) {
            enqueueCallback(group, payment, now);
        }

        return new Result(payment, group.currency());
    }

    private void enqueueCallback(BillGroup group, Payment payment, Instant now) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("event_type", "PAYMENT_RECORDED");
        payload.put("transaction_id", payment.id());
        payload.put("group_id", group.id());
        payload.put("from_participant_id", payment.fromParticipantId());
        payload.put("to_participant_id", payment.toParticipantId());
        payload.put("status", payment.status());
        payload.put("amount", Map.of("value", payment.amount().toPlainString(), "currency", group.currency()));
        payload.put("completed_at", payment.completedAt().toString());
        payload.put("request_id", payment.requestId());

        callbackRepo.enqueue(new TransactionCallback(
                UUID.randomUUID(), group.id(), payment.id(), "PAYMENT_RECORDED",
                group.callbackUrl(), toJson(payload), "PENDING", 0, null, null, now, now, null));

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    callbackDispatcher.dispatchPendingAsync();
                }
            });
        }
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize callback payload", ex);
        }
    }
}
