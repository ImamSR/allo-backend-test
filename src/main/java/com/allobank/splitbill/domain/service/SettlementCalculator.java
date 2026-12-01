/** Purpose: Pure deterministic balance & minimum-transfer settlement engine | Caller: CalculateSettlementUseCase, RecordPaymentUseCase | Deps: Domain models | Public API: calculate() | Side Effects: None. */
package com.allobank.splitbill.domain.service;

import com.allobank.splitbill.domain.model.BillGroup;
import com.allobank.splitbill.domain.model.Money;
import com.allobank.splitbill.domain.model.Participant;
import com.allobank.splitbill.domain.model.ServiceCharge;
import com.allobank.splitbill.domain.model.SettlementSummary;
import com.allobank.splitbill.domain.model.SettlementSummary.ParticipantBalance;
import com.allobank.splitbill.domain.model.SettlementSummary.SettlementTransfer;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.UUID;

public class SettlementCalculator {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(Money.SCALE, Money.ROUNDING);

    public SettlementSummary calculate(
            BillGroup group,
            String githubUsername,
            Map<UUID, BigDecimal> paidByParticipant,
            Map<UUID, BigDecimal> shareByParticipant,
            Map<UUID, BigDecimal> settledPaidByParticipant,
            Map<UUID, BigDecimal> settledReceivedByParticipant
    ) {
        BigDecimal totalExpenses = ZERO;
        List<ParticipantBalance> balances = new ArrayList<>(group.participants().size());

        // Max-heaps ordered by amount DESC, then UUID ASC for deterministic output
        Comparator<PartyPosition> byAmountDescThenId = Comparator
                .comparing(PartyPosition::amount, Comparator.reverseOrder())
                .thenComparing(p -> p.participant().id().toString());

        PriorityQueue<PartyPosition> creditors = new PriorityQueue<>(byAmountDescThenId);
        PriorityQueue<PartyPosition> debtors = new PriorityQueue<>(byAmountDescThenId);

        List<Participant> sortedMembers = group.participants().stream()
                .sorted(Comparator.comparing(Participant::name, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(p -> p.id().toString()))
                .toList();

        for (Participant member : sortedMembers) {
            BigDecimal paid = scaled(paidByParticipant.get(member.id()));
            BigDecimal share = scaled(shareByParticipant.get(member.id()));
            BigDecimal settledPaid = scaled(settledPaidByParticipant.get(member.id()));
            BigDecimal settledReceived = scaled(settledReceivedByParticipant.get(member.id()));

            totalExpenses = totalExpenses.add(paid);
            // Positive net => others owe this person; Negative net => this person owes others
            BigDecimal net = paid.subtract(share).add(settledPaid).subtract(settledReceived);

            balances.add(new ParticipantBalance(member.id(), member.name(), paid, share, settledPaid, settledReceived, net));

            int cmp = net.compareTo(ZERO);
            if (cmp > 0) {
                creditors.add(new PartyPosition(member, net));
            } else if (cmp < 0) {
                debtors.add(new PartyPosition(member, net.abs()));
            }
        }

        List<SettlementTransfer> transfers = minimizeTransfers(debtors, creditors);
        ServiceCharge serviceCharge = ServiceCharge.calculate(githubUsername, totalExpenses);

        return new SettlementSummary(
                group.id(),
                group.name(),
                group.currency(),
                totalExpenses,
                serviceCharge,
                List.copyOf(balances),
                List.copyOf(transfers)
        );
    }

    private List<SettlementTransfer> minimizeTransfers(
            PriorityQueue<PartyPosition> debtors,
            PriorityQueue<PartyPosition> creditors
    ) {
        List<SettlementTransfer> transfers = new ArrayList<>();
        while (!debtors.isEmpty() && !creditors.isEmpty()) {
            PartyPosition debtor = debtors.poll();
            PartyPosition creditor = creditors.poll();

            BigDecimal transferAmount = debtor.amount().min(creditor.amount());
            transfers.add(new SettlementTransfer(
                    debtor.participant().id(),
                    debtor.participant().name(),
                    creditor.participant().id(),
                    creditor.participant().name(),
                    transferAmount
            ));

            BigDecimal debtorLeft = debtor.amount().subtract(transferAmount);
            BigDecimal creditorLeft = creditor.amount().subtract(transferAmount);
            if (debtorLeft.compareTo(ZERO) > 0) {
                debtors.add(new PartyPosition(debtor.participant(), debtorLeft));
            }
            if (creditorLeft.compareTo(ZERO) > 0) {
                creditors.add(new PartyPosition(creditor.participant(), creditorLeft));
            }
        }
        return transfers;
    }

    private static BigDecimal scaled(BigDecimal val) {
        return val == null ? ZERO : val.setScale(Money.SCALE, Money.ROUNDING);
    }

    private record PartyPosition(Participant participant, BigDecimal amount) {}
}
