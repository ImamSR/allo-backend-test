/** Purpose: Record expense with split math, audit log, and outbox callback | Caller: BillGroupController | Deps: BillGroupRepository, LedgerRepository, TransactionCallbackRepository, AuditLogRepository | Public API: execute() | Side Effects: Postgres INSERT & post-commit async callback. */
package com.allobank.splitbill.application.usecase;

import com.allobank.splitbill.domain.exception.DomainException;
import com.allobank.splitbill.domain.exception.DomainException.ErrorCode;
import com.allobank.splitbill.domain.model.BillGroup;
import com.allobank.splitbill.domain.model.Expense;
import com.allobank.splitbill.domain.model.SplitType;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class AddExpenseUseCase {

    private final BillGroupRepository groupRepo;
    private final LedgerRepository ledgerRepo;
    private final TransactionCallbackRepository callbackRepo;
    private final AuditLogRepository auditRepo;
    private final TransactionCallbackDispatcher callbackDispatcher;
    private final ObjectMapper objectMapper;

    public record Command(
            UUID actorUserId,
            UUID groupId,
            UUID paidByParticipantId,
            String description,
            BigDecimal amount,
            SplitType splitType,
            List<UUID> participantIds,
            Map<UUID, BigDecimal> exactShares,
            Map<UUID, BigDecimal> percentages,
            String requestId
    ) {}

    public record Result(Expense expense, String currency) {}

    public AddExpenseUseCase(BillGroupRepository groupRepo, LedgerRepository ledgerRepo,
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
        SplitType type = cmd.splitType() == null ? SplitType.EQUAL : cmd.splitType();
        Expense expense = switch (type) {
            case EQUAL -> Expense.createEqual(group, cmd.paidByParticipantId(), cmd.actorUserId(),
                    cmd.requestId(), cmd.description(), cmd.amount(), cmd.participantIds(), now);
            case EXACT -> Expense.createExact(group, cmd.paidByParticipantId(), cmd.actorUserId(),
                    cmd.requestId(), cmd.description(), cmd.amount(), cmd.exactShares(), now);
            case PERCENTAGE -> Expense.createPercentage(group, cmd.paidByParticipantId(), cmd.actorUserId(),
                    cmd.requestId(), cmd.description(), cmd.amount(), cmd.percentages(), now);
        };

        ledgerRepo.saveExpense(expense);

        auditRepo.append(new AuditEntry(UUID.randomUUID(), cmd.requestId(), cmd.actorUserId(), group.id(),
                "EXPENSE_RECORDED", "EXPENSE", expense.id(), "SUCCESS",
                "amount=" + expense.amount().toPlainString() + " " + group.currency() + ",split=" + type, now));

        if (group.callbackUrl() != null && !group.callbackUrl().isBlank()) {
            enqueueCallback(group, expense, now);
        }

        return new Result(expense, group.currency());
    }

    private void enqueueCallback(BillGroup group, Expense expense, Instant now) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("event_type", "EXPENSE_RECORDED");
        payload.put("transaction_id", expense.id());
        payload.put("group_id", group.id());
        payload.put("status", expense.status());
        payload.put("amount", Map.of("value", expense.amount().toPlainString(), "currency", group.currency()));
        payload.put("completed_at", expense.completedAt().toString());
        payload.put("request_id", expense.requestId());

        callbackRepo.enqueue(new TransactionCallback(
                UUID.randomUUID(), group.id(), expense.id(), "EXPENSE_RECORDED",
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
