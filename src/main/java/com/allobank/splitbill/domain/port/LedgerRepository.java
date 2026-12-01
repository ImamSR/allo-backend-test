/** Purpose: Financial ledger persistence & flat aggregation port (no N+1) | Caller: Expense/Payment/Settlement/Ledger use cases | Deps: Expense, Payment | Public API: saveExpense, savePayment, sum*, find* | Side Effects: None (interface). */
package com.allobank.splitbill.domain.port;

import com.allobank.splitbill.domain.model.Expense;
import com.allobank.splitbill.domain.model.Payment;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface LedgerRepository {

    Expense saveExpense(Expense expense);

    Payment savePayment(Payment payment);

    Map<UUID, BigDecimal> sumPaidByParticipant(UUID groupId);

    Map<UUID, BigDecimal> sumShareByParticipant(UUID groupId);

    Map<UUID, BigDecimal> sumSettledPaidByParticipant(UUID groupId);

    Map<UUID, BigDecimal> sumSettledReceivedByParticipant(UUID groupId);

    List<Expense> findExpensesByGroup(UUID groupId);

    List<Payment> findPaymentsByGroup(UUID groupId);
}
