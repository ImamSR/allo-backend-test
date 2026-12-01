/** Purpose: Settlement calculation output models | Caller: SettlementCalculator, CalculateSettlementUseCase | Deps: ServiceCharge | Public API: SettlementSummary, ParticipantBalance, SettlementTransfer | Side Effects: None. */
package com.allobank.splitbill.domain.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record SettlementSummary(
        UUID groupId,
        String groupName,
        String currency,
        BigDecimal totalExpenses,
        ServiceCharge serviceCharge,
        List<ParticipantBalance> balances,
        List<SettlementTransfer> transfers
) {

    public record ParticipantBalance(
            UUID participantId,
            String participantName,
            BigDecimal totalPaid,
            BigDecimal totalShare,
            BigDecimal totalSettledPaid,
            BigDecimal totalSettledReceived,
            BigDecimal netBalance
    ) {}

    public record SettlementTransfer(
            UUID fromParticipantId,
            String fromParticipantName,
            UUID toParticipantId,
            String toParticipantName,
            BigDecimal amount
    ) {}
}
