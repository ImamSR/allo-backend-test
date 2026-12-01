/** Purpose: Computes personalized service_charge_pct & amount from GitHub username | Caller: SettlementCalculator | Deps: Money | Public API: calculate() | Side Effects: None. */
package com.allobank.splitbill.domain.model;

import com.allobank.splitbill.domain.exception.DomainException;
import com.allobank.splitbill.domain.exception.DomainException.ErrorCode;
import java.math.BigDecimal;
import java.util.Locale;

public record ServiceCharge(int percentage, BigDecimal amount) {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public static ServiceCharge calculate(String githubUsername, BigDecimal totalExpenses) {
        if (githubUsername == null || githubUsername.isBlank()) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "GitHub username is required for service charge calculation");
        }
        int asciiSum = githubUsername.trim().toLowerCase(Locale.ROOT).chars().sum();
        int pct = asciiSum % 10;
        BigDecimal base = Money.requireNonNegative(totalExpenses, "totalExpenses");
        BigDecimal chargeAmount = base
                .multiply(BigDecimal.valueOf(pct))
                .divide(HUNDRED, Money.SCALE, Money.ROUNDING);
        return new ServiceCharge(pct, chargeAmount);
    }
}
