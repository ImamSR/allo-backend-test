/** Purpose: Unit tests for settlement math, split strategies, service charge, and BOLA | Caller: Maven Surefire | Deps: JUnit 5, pure domain classes | Public API: Test methods | Side Effects: None. */
package com.allobank.splitbill.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.allobank.splitbill.domain.exception.DomainException;
import com.allobank.splitbill.domain.exception.DomainException.ErrorCode;
import com.allobank.splitbill.domain.model.BillGroup;
import com.allobank.splitbill.domain.model.Expense;
import com.allobank.splitbill.domain.model.ExpenseSplit;
import com.allobank.splitbill.domain.model.Participant;
import com.allobank.splitbill.domain.model.ServiceCharge;
import com.allobank.splitbill.domain.model.SettlementSummary;
import com.allobank.splitbill.domain.service.SettlementCalculator;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SettlementCalculatorTest {

    private final SettlementCalculator calculator = new SettlementCalculator();

    @Test
    void serviceChargeComputesDynamicallyFromLowercaseGithubUsername() {
        // imamsr: 105+109+97+109+115+114 = 649 -> 649 % 10 = 9%
        ServiceCharge imamsr = ServiceCharge.calculate("imamsr", new BigDecimal("150000.00"));
        assertEquals(9, imamsr.percentage());
        assertEquals(new BigDecimal("13500.00"), imamsr.amount());

        // Case-insensitive check
        ServiceCharge upper = ServiceCharge.calculate("IMAMSR", new BigDecimal("100.00"));
        assertEquals(9, upper.percentage());
        assertEquals(new BigDecimal("9.00"), upper.amount());

        // README example: johndoe47 -> 850 % 10 = 0%
        ServiceCharge readmeExample = ServiceCharge.calculate("johndoe47", new BigDecimal("500.00"));
        assertEquals(0, readmeExample.percentage());
        assertEquals(new BigDecimal("0.00"), readmeExample.amount());
    }

    @Test
    void equalSplitDistributesPennyRemainderWithoutLosingCents() {
        UUID owner = UUID.randomUUID();
        BillGroup group = BillGroup.create(owner, "Team Lunch", "IDR", List.of("Alice", "Bob", "Charlie"), null, null, Instant.now());
        Participant alice = group.participants().get(0);

        Expense expense = Expense.createEqual(group, alice.id(), owner, "req_1", "Lunch", new BigDecimal("100.00"), null, Instant.now());

        BigDecimal sum = expense.splits().stream()
                .map(ExpenseSplit::shareAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(new BigDecimal("100.00"), sum);
        assertEquals(1, expense.splits().stream().filter(s -> s.shareAmount().equals(new BigDecimal("33.34"))).count());
        assertEquals(2, expense.splits().stream().filter(s -> s.shareAmount().equals(new BigDecimal("33.33"))).count());
    }

    @Test
    void exactAndPercentageSplitsEnforceStrictTotals() {
        UUID owner = UUID.randomUUID();
        BillGroup group = BillGroup.create(owner, "Trip", "IDR", List.of("Alice", "Bob"), null, null, Instant.now());
        UUID alice = group.participants().get(0).id();
        UUID bob = group.participants().get(1).id();

        Expense exact = Expense.createExact(group, alice, owner, "req_2", "Hotel", new BigDecimal("250.00"),
                Map.of(alice, new BigDecimal("100.00"), bob, new BigDecimal("150.00")), Instant.now());
        assertEquals(new BigDecimal("250.00"), exact.amount());

        DomainException badExact = assertThrows(DomainException.class, () ->
                Expense.createExact(group, alice, owner, "req_3", "Bad", new BigDecimal("250.00"),
                        Map.of(alice, new BigDecimal("100.00"), bob, new BigDecimal("100.00")), Instant.now()));
        assertEquals(ErrorCode.INVALID_SPLIT, badExact.errorCode());

        Expense pct = Expense.createPercentage(group, alice, owner, "req_4", "Dinner", new BigDecimal("100.00"),
                Map.of(alice, new BigDecimal("33.33"), bob, new BigDecimal("66.67")), Instant.now());
        BigDecimal pctSum = pct.splits().stream().map(ExpenseSplit::shareAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(new BigDecimal("100.00"), pctSum);
    }

    @Test
    void settlementMinimizesTransfersAndReconcilesRecordedPayments() {
        UUID owner = UUID.randomUUID();
        BillGroup group = BillGroup.create(owner, "Bali Trip", "IDR", List.of("Alice", "Bob", "Charlie"), null, null, Instant.now());
        UUID alice = group.participants().get(0).id();
        UUID bob = group.participants().get(1).id();
        UUID charlie = group.participants().get(2).id();

        // Alice paid 300, Bob paid 60, Charlie paid 0 -> Total 360, equal share 120 each
        // Net before payments: Alice +180, Bob -60, Charlie -120 -> 2 transfers: Charlie->Alice 120, Bob->Alice 60
        SettlementSummary beforePayment = calculator.calculate(
                group,
                "imamsr",
                Map.of(alice, new BigDecimal("300.00"), bob, new BigDecimal("60.00")),
                Map.of(alice, new BigDecimal("120.00"), bob, new BigDecimal("120.00"), charlie, new BigDecimal("120.00")),
                Map.of(),
                Map.of()
        );

        assertEquals(new BigDecimal("360.00"), beforePayment.totalExpenses());
        assertEquals(9, beforePayment.serviceCharge().percentage());
        assertEquals(new BigDecimal("32.40"), beforePayment.serviceCharge().amount());
        assertEquals(2, beforePayment.transfers().size());
        assertEquals(new BigDecimal("120.00"), beforePayment.transfers().get(0).amount());
        assertEquals(new BigDecimal("60.00"), beforePayment.transfers().get(1).amount());

        // After Charlie pays Alice 120.00, only Bob->Alice 60.00 remains
        SettlementSummary afterPayment = calculator.calculate(
                group,
                "imamsr",
                Map.of(alice, new BigDecimal("300.00"), bob, new BigDecimal("60.00")),
                Map.of(alice, new BigDecimal("120.00"), bob, new BigDecimal("120.00"), charlie, new BigDecimal("120.00")),
                Map.of(charlie, new BigDecimal("120.00")),
                Map.of(alice, new BigDecimal("120.00"))
        );

        assertEquals(1, afterPayment.transfers().size());
        assertEquals(bob, afterPayment.transfers().get(0).fromParticipantId());
        assertEquals(alice, afterPayment.transfers().get(0).toParticipantId());
        assertEquals(new BigDecimal("60.00"), afterPayment.transfers().get(0).amount());
    }

    @Test
    void billGroupEnforcesOwnerBolaCheck() {
        UUID owner = UUID.randomUUID();
        UUID intruder = UUID.randomUUID();
        BillGroup group = BillGroup.create(owner, "Private Group", "IDR", List.of("A", "B"), null, null, Instant.now());

        group.assertOwnedBy(owner);
        DomainException ex = assertThrows(DomainException.class, () -> group.assertOwnedBy(intruder));
        assertEquals(ErrorCode.FORBIDDEN, ex.errorCode());
        assertTrue(ex.getMessage().contains("not authorized"));
    }
}
