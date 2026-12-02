/** Purpose: Fetch immutable group ledger (expenses, payments, audit trail) | Caller: BillGroupController | Deps: BillGroupRepository, LedgerRepository, AuditLogRepository | Public API: execute() | Side Effects: Read-only DB queries. */
package com.allobank.splitbill.application.usecase;

import com.allobank.splitbill.domain.exception.DomainException;
import com.allobank.splitbill.domain.exception.DomainException.ErrorCode;
import com.allobank.splitbill.domain.model.BillGroup;
import com.allobank.splitbill.domain.model.Expense;
import com.allobank.splitbill.domain.model.Payment;
import com.allobank.splitbill.domain.port.AuditLogRepository;
import com.allobank.splitbill.domain.port.AuditLogRepository.AuditEntry;
import com.allobank.splitbill.domain.port.BillGroupRepository;
import com.allobank.splitbill.domain.port.LedgerRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetLedgerUseCase {

    private final BillGroupRepository groupRepo;
    private final LedgerRepository ledgerRepo;
    private final AuditLogRepository auditRepo;

    public record LedgerView(BillGroup group, List<Expense> expenses, List<Payment> payments, List<AuditEntry> auditLogs) {}

    public GetLedgerUseCase(BillGroupRepository groupRepo, LedgerRepository ledgerRepo, AuditLogRepository auditRepo) {
        this.groupRepo = groupRepo;
        this.ledgerRepo = ledgerRepo;
        this.auditRepo = auditRepo;
    }

    @Transactional(readOnly = true)
    public LedgerView execute(UUID actorUserId, UUID groupId) {
        BillGroup group = groupRepo.findById(groupId)
                .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Bill group not found"));
        group.assertOwnedBy(actorUserId);

        return new LedgerView(
                group,
                ledgerRepo.findExpensesByGroup(groupId),
                ledgerRepo.findPaymentsByGroup(groupId),
                auditRepo.findByGroup(groupId)
        );
    }
}
