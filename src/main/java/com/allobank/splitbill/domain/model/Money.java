/** Purpose: Immutable ISO-4217 Money VO (BigDecimal scale 2) | Caller: Domain & API | Deps: DomainException | Public API: of, zero, requirePositive, add, subtract | Side Effects: None. */
package com.allobank.splitbill.domain.model;

import com.allobank.splitbill.domain.exception.DomainException;
import com.allobank.splitbill.domain.exception.DomainException.ErrorCode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

public record Money(BigDecimal value, String currency) {

    public static final int SCALE = 2;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
    public static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");
    private static final Pattern CURRENCY_PATTERN = Pattern.compile("^[A-Z]{3}$");

    public Money {
        if (value == null) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Monetary value is required");
        }
        if (currency == null || !CURRENCY_PATTERN.matcher(currency).matches()) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Currency must be a 3-letter uppercase ISO-4217 code");
        }
        value = value.setScale(SCALE, ROUNDING);
        if (value.abs().compareTo(MAX_AMOUNT) > 0) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Monetary value exceeds allowed limit");
        }
    }

    public static Money of(BigDecimal value, String currency) {
        return new Money(value, currency);
    }

    public static Money zero(String currency) {
        return new Money(BigDecimal.ZERO, currency);
    }

    public static BigDecimal requirePositive(BigDecimal amount, String fieldName) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, fieldName + " must be greater than zero");
        }
        BigDecimal scaled = amount.setScale(SCALE, ROUNDING);
        if (scaled.compareTo(MAX_AMOUNT) > 0) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, fieldName + " exceeds allowed limit");
        }
        return scaled;
    }

    public static BigDecimal requireNonNegative(BigDecimal amount, String fieldName) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, fieldName + " must be zero or greater");
        }
        BigDecimal scaled = amount.setScale(SCALE, ROUNDING);
        if (scaled.compareTo(MAX_AMOUNT) > 0) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, fieldName + " exceeds allowed limit");
        }
        return scaled;
    }

    public Money add(Money other) {
        assertSameCurrency(other);
        return new Money(this.value.add(other.value), this.currency);
    }

    public Money subtract(Money other) {
        assertSameCurrency(other);
        return new Money(this.value.subtract(other.value), this.currency);
    }

    private void assertSameCurrency(Money other) {
        if (!this.currency.equals(other.currency)) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Currency mismatch: " + this.currency + " vs " + other.currency);
        }
    }
}
