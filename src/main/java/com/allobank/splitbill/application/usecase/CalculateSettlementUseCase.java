/** Purpose: Compute group settlement summary & personalized service charge | Caller: BillGroupController | Deps: BillGroupRepository, LedgerRepository, SettlementCalculator | Public API: execute() | Side Effects: Read-only DB queries. */
package com.allobank.splitbill.application.usecase;

import com.allobank.splitbill.domain.exception.DomainException;
import com.allobank.splitbill.domain.exception.DomainException.ErrorCode;
import com.allobank.splitbill.domain.model.BillGroup;
import com.allobank.splitbill.domain.model.SettlementSummary;
import com.allobank.splitbill.domain.port.BillGroupRepository;
import com.allobank.splitbill.domain.port.LedgerRepository;
import com.allobank.splitbill.domain.service.SettlementCalculator;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CalculateSettlementUseCase {

    private final BillGroupRepository groupRepo;
    private final LedgerRepository ledgerRepo;
    private final SettlementCalculator calculator = new SettlementCalculator();
    private final String githubUsername;

    public CalculateSettlementUseCase(
            BillGroupRepository groupRepo,
            LedgerRepository ledgerRepo,
            @Value("${app.github-username}") String githubUsername
    ) {
        this.groupRepo = groupRepo;
        this.ledgerRepo = ledgerRepo;
        this.githubUsername = githubUsername;
    }

    @Transactional(readOnly = true)
    public SettlementSummary execute(UUID actorUserId, UUID groupId) {
        BillGroup group = groupRepo.findById(groupId)
                .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Bill group not found"));
        group.assertOwnedBy(actorUserId);

        return calculator.calculate(
                group,
                githubUsername,
                ledgerRepo.sumPaidByParticipant(groupId),
                ledgerRepo.sumShareByParticipant(groupId),
                ledgerRepo.sumSettledPaidByParticipant(groupId),
                ledgerRepo.sumSettledReceivedByParticipant(groupId)
        );
    }
}
