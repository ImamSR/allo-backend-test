/** Purpose: Supported expense split strategies | Caller: Expense, API DTOs | Deps: None | Public API: EQUAL, EXACT, PERCENTAGE | Side Effects: None. */
package com.allobank.splitbill.domain.model;

public enum SplitType {
    EQUAL,
    EXACT,
    PERCENTAGE
}
