/** Purpose: Immutable expense split line-item | Caller: Expense, LedgerRepository | Deps: None | Public API: ExpenseSplit record | Side Effects: None. */
package com.allobank.splitbill.domain.model;

import java.math.BigDecimal;
import java.util.UUID;

public record ExpenseSplit(
        UUID id,
        UUID expenseId,
        UUID groupId,
        UUID participantId,
        BigDecimal shareAmount,
        BigDecimal sharePercentage
) {}
