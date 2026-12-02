/** Purpose: Append-only LedgerRepository JPA adapter with flat GROUP BY aggregations | Caller: Expense/Payment/Settlement/Ledger use cases | Deps: Expense/Split/Payment JPA repos | Public API: saveExpense, savePayment, sum*, find* | Side Effects: Postgres I/O. */
package com.allobank.splitbill.infrastructure.persistence.adapter;

import com.allobank.splitbill.domain.model.Expense;
import com.allobank.splitbill.domain.model.ExpenseSplit;
import com.allobank.splitbill.domain.model.Payment;
import com.allobank.splitbill.domain.model.SplitType;
import com.allobank.splitbill.domain.port.LedgerRepository;
import com.allobank.splitbill.infrastructure.persistence.entity.ExpenseEntity;
import com.allobank.splitbill.infrastructure.persistence.entity.ExpenseSplitEntity;
import com.allobank.splitbill.infrastructure.persistence.entity.PaymentEntity;
import com.allobank.splitbill.infrastructure.persistence.jpa.ExpenseJpaRepository;
import com.allobank.splitbill.infrastructure.persistence.jpa.ExpenseSplitJpaRepository;
import com.allobank.splitbill.infrastructure.persistence.jpa.PaymentJpaRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;

@Repository
public class LedgerRepositoryAdapter implements LedgerRepository {

    private final ExpenseJpaRepository expenseJpa;
    private final ExpenseSplitJpaRepository splitJpa;
    private final PaymentJpaRepository paymentJpa;
    private final EntityManager em;

    public LedgerRepositoryAdapter(ExpenseJpaRepository expenseJpa, ExpenseSplitJpaRepository splitJpa,
                                   PaymentJpaRepository paymentJpa, EntityManager em) {
        this.expenseJpa = expenseJpa;
        this.splitJpa = splitJpa;
        this.paymentJpa = paymentJpa;
        this.em = em;
    }

    @Override
    public Expense saveExpense(Expense e) {
        em.persist(new ExpenseEntity(e.id(), e.groupId(), e.paidByParticipantId(), e.recordedByUserId(),
                e.requestId(), e.description(), e.amount(), e.splitType().name(), e.status(), e.completedAt(), e.createdAt()));
        for (ExpenseSplit s : e.splits()) {
            em.persist(new ExpenseSplitEntity(s.id(), s.expenseId(), s.groupId(), s.participantId(), s.shareAmount(), s.sharePercentage()));
        }
        em.flush();
        return e;
    }

    @Override
    public Payment savePayment(Payment p) {
        em.persist(new PaymentEntity(p.id(), p.groupId(), p.fromParticipantId(), p.toParticipantId(),
                p.recordedByUserId(), p.requestId(), p.amount(), p.note(), p.status(), p.completedAt(), p.createdAt()));
        em.flush();
        return p;
    }

    @Override
    public Map<UUID, BigDecimal> sumPaidByParticipant(UUID groupId) {
        return toSumMap(expenseJpa.sumPaidByParticipant(groupId));
    }

    @Override
    public Map<UUID, BigDecimal> sumShareByParticipant(UUID groupId) {
        return toSumMap(splitJpa.sumShareByParticipant(groupId));
    }

    @Override
    public Map<UUID, BigDecimal> sumSettledPaidByParticipant(UUID groupId) {
        return toSumMap(paymentJpa.sumSettledPaidByParticipant(groupId));
    }

    @Override
    public Map<UUID, BigDecimal> sumSettledReceivedByParticipant(UUID groupId) {
        return toSumMap(paymentJpa.sumSettledReceivedByParticipant(groupId));
    }

    @Override
    public List<Expense> findExpensesByGroup(UUID groupId) {
        List<ExpenseEntity> expenses = expenseJpa.findByGroupIdOrderByCreatedAtDesc(groupId);
        if (expenses.isEmpty()) {
            return List.of();
        }
        // Single batch fetch for all splits in group avoids N+1 queries
        Map<UUID, List<ExpenseSplit>> splitsByExpense = splitJpa.findByGroupId(groupId).stream()
                .map(s -> new ExpenseSplit(s.getId(), s.getExpenseId(), s.getGroupId(), s.getParticipantId(), s.getShareAmount(), s.getSharePercentage()))
                .collect(Collectors.groupingBy(ExpenseSplit::expenseId));

        return expenses.stream()
                .map(e -> new Expense(e.getId(), e.getGroupId(), e.getPaidByParticipantId(), e.getRecordedByUserId(),
                        e.getRequestId(), e.getDescription(), e.getAmount(), SplitType.valueOf(e.getSplitType()),
                        e.getStatus(), e.getCompletedAt(), e.getCreatedAt(),
                        splitsByExpense.getOrDefault(e.getId(), List.of())))
                .toList();
    }

    @Override
    public List<Payment> findPaymentsByGroup(UUID groupId) {
        return paymentJpa.findByGroupIdOrderByCreatedAtDesc(groupId).stream()
                .map(p -> new Payment(p.getId(), p.getGroupId(), p.getFromParticipantId(), p.getToParticipantId(),
                        p.getRecordedByUserId(), p.getRequestId(), p.getAmount(), p.getNote(),
                        p.getStatus(), p.getCompletedAt(), p.getCreatedAt()))
                .toList();
    }

    private static Map<UUID, BigDecimal> toSumMap(List<Object[]> rows) {
        Map<UUID, BigDecimal> map = new HashMap<>(rows.size());
        for (Object[] row : rows) {
            map.put((UUID) row[0], (BigDecimal) row[1]);
        }
        return map;
    }
}
