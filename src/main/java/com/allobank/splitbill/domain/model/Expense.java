/** Purpose: Immutable Expense ledger entry with EQUAL/EXACT/PERCENTAGE split math | Caller: AddExpenseUseCase | Deps: BillGroup, Money, SplitType | Public API: createEqual, createExact, createPercentage | Side Effects: None. */
package com.allobank.splitbill.domain.model;

import com.allobank.splitbill.domain.exception.DomainException;
import com.allobank.splitbill.domain.exception.DomainException.ErrorCode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public record Expense(
        UUID id,
        UUID groupId,
        UUID paidByParticipantId,
        UUID recordedByUserId,
        String requestId,
        String description,
        BigDecimal amount,
        SplitType splitType,
        String status,
        Instant completedAt,
        Instant createdAt,
        List<ExpenseSplit> splits
) {

    private static final BigDecimal ONE_CENT = new BigDecimal("0.01");
    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    public static Expense createEqual(
            BillGroup group,
            UUID paidByParticipantId,
            UUID recordedByUserId,
            String requestId,
            String description,
            BigDecimal rawAmount,
            List<UUID> beneficiaryIds,
            Instant now
    ) {
        BigDecimal total = validateHeader(group, paidByParticipantId, description, rawAmount);
        List<UUID> targets = (beneficiaryIds == null || beneficiaryIds.isEmpty())
                ? group.participants().stream().map(Participant::id).toList()
                : deduplicateAndValidateMembers(group, beneficiaryIds);

        // Sort deterministically so cent remainders are reproducible across runs
        List<UUID> sorted = targets.stream().sorted(Comparator.comparing(UUID::toString)).toList();
        BigDecimal count = BigDecimal.valueOf(sorted.size());
        BigDecimal baseShare = total.divide(count, Money.SCALE, RoundingMode.DOWN);
        BigDecimal remainder = total.subtract(baseShare.multiply(count));
        int extraCents = remainder.movePointRight(Money.SCALE).intValueExact();

        UUID expenseId = UUID.randomUUID();
        List<ExpenseSplit> splits = new ArrayList<>(sorted.size());
        for (int i = 0; i < sorted.size(); i++) {
            BigDecimal share = i < extraCents ? baseShare.add(ONE_CENT) : baseShare;
            splits.add(new ExpenseSplit(UUID.randomUUID(), expenseId, group.id(), sorted.get(i), share, null));
        }

        return new Expense(expenseId, group.id(), paidByParticipantId, recordedByUserId, requestId,
                description.trim(), total, SplitType.EQUAL, "COMPLETED", now, now, List.copyOf(splits));
    }

    public static Expense createExact(
            BillGroup group,
            UUID paidByParticipantId,
            UUID recordedByUserId,
            String requestId,
            String description,
            BigDecimal rawAmount,
            Map<UUID, BigDecimal> exactShares,
            Instant now
    ) {
        BigDecimal total = validateHeader(group, paidByParticipantId, description, rawAmount);
        if (exactShares == null || exactShares.isEmpty()) {
            throw new DomainException(ErrorCode.INVALID_SPLIT, "EXACT split requires participant amounts");
        }

        UUID expenseId = UUID.randomUUID();
        BigDecimal sum = BigDecimal.ZERO.setScale(Money.SCALE, Money.ROUNDING);
        List<ExpenseSplit> splits = new ArrayList<>(exactShares.size());

        for (Map.Entry<UUID, BigDecimal> entry : exactShares.entrySet()) {
            group.requireParticipant(entry.getKey());
            BigDecimal share = Money.requireNonNegative(entry.getValue(), "split amount");
            sum = sum.add(share);
            splits.add(new ExpenseSplit(UUID.randomUUID(), expenseId, group.id(), entry.getKey(), share, null));
        }

        if (sum.compareTo(total) != 0) {
            throw new DomainException(ErrorCode.INVALID_SPLIT,
                    "Exact split sum (" + sum + ") must equal expense amount (" + total + ")");
        }

        return new Expense(expenseId, group.id(), paidByParticipantId, recordedByUserId, requestId,
                description.trim(), total, SplitType.EXACT, "COMPLETED", now, now, List.copyOf(splits));
    }

    public static Expense createPercentage(
            BillGroup group,
            UUID paidByParticipantId,
            UUID recordedByUserId,
            String requestId,
            String description,
            BigDecimal rawAmount,
            Map<UUID, BigDecimal> percentages,
            Instant now
    ) {
        BigDecimal total = validateHeader(group, paidByParticipantId, description, rawAmount);
        if (percentages == null || percentages.isEmpty()) {
            throw new DomainException(ErrorCode.INVALID_SPLIT, "PERCENTAGE split requires participant percentages");
        }

        List<Map.Entry<UUID, BigDecimal>> sorted = percentages.entrySet().stream()
                .sorted(Comparator.comparing(e -> e.getKey().toString()))
                .toList();

        BigDecimal pctSum = BigDecimal.ZERO.setScale(Money.SCALE, Money.ROUNDING);
        for (Map.Entry<UUID, BigDecimal> entry : sorted) {
            group.requireParticipant(entry.getKey());
            BigDecimal pct = Money.requireNonNegative(entry.getValue(), "split percentage");
            if (pct.compareTo(HUNDRED) > 0) {
                throw new DomainException(ErrorCode.INVALID_SPLIT, "Percentage cannot exceed 100.00");
            }
            pctSum = pctSum.add(pct);
        }

        if (pctSum.compareTo(HUNDRED) != 0) {
            throw new DomainException(ErrorCode.INVALID_SPLIT,
                    "Split percentages must sum to 100.00, got " + pctSum);
        }

        UUID expenseId = UUID.randomUUID();
        List<ExpenseSplit> splits = new ArrayList<>(sorted.size());
        BigDecimal allocated = BigDecimal.ZERO.setScale(Money.SCALE, Money.ROUNDING);

        for (int i = 0; i < sorted.size(); i++) {
            Map.Entry<UUID, BigDecimal> entry = sorted.get(i);
            BigDecimal pct = entry.getValue().setScale(Money.SCALE, Money.ROUNDING);
            // Last participant absorbs any +/-0.01 rounding residual so sum(shares) == total strictly
            BigDecimal share = (i == sorted.size() - 1)
                    ? total.subtract(allocated)
                    : total.multiply(pct).divide(HUNDRED, Money.SCALE, Money.ROUNDING);
            allocated = allocated.add(share);
            splits.add(new ExpenseSplit(UUID.randomUUID(), expenseId, group.id(), entry.getKey(), share, pct));
        }

        return new Expense(expenseId, group.id(), paidByParticipantId, recordedByUserId, requestId,
                description.trim(), total, SplitType.PERCENTAGE, "COMPLETED", now, now, List.copyOf(splits));
    }

    private static BigDecimal validateHeader(BillGroup group, UUID paidByParticipantId, String description, BigDecimal rawAmount) {
        if (description == null || description.isBlank()) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Expense description is required");
        }
        group.requireParticipant(paidByParticipantId);
        return Money.requirePositive(rawAmount, "amount");
    }

    private static List<UUID> deduplicateAndValidateMembers(BillGroup group, List<UUID> ids) {
        Set<UUID> seen = new HashSet<>();
        List<UUID> result = new ArrayList<>(ids.size());
        for (UUID id : ids) {
            group.requireParticipant(id);
            if (!seen.add(id)) {
                throw new DomainException(ErrorCode.INVALID_SPLIT, "Duplicate participant in split: " + id);
            }
            result.add(id);
        }
        return result;
    }
}
