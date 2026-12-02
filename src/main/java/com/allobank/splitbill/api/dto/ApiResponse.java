/** Purpose: Uniform metadata response envelope & ISO-4217 MoneyDto | Caller: All REST controllers & GlobalExceptionHandler | Deps: RequestContextFilter | Public API: ApiResponse, Meta, MoneyDto | Side Effects: None. */
package com.allobank.splitbill.api.dto;

import com.allobank.splitbill.infrastructure.security.RequestContextFilter;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ApiResponse<T>(Meta meta, T data) {

    public record Meta(
            String code,
            String message,
            String requestId,
            Instant timestamp,
            Boolean idempotencyReplayed,
            List<String> details
    ) {}

    public record MoneyDto(String value, String currency) {
        public static MoneyDto of(BigDecimal amount, String currency) {
            return new MoneyDto(amount.toPlainString(), currency);
        }
    }

    public static <T> ApiResponse<T> ok(String code, String message, T data) {
        return new ApiResponse<>(
                new Meta(code, message, RequestContextFilter.currentRequestId(), Instant.now(), null, null),
                data
        );
    }

    public static <T> ApiResponse<T> idempotent(String code, String message, T data, boolean replayed) {
        return new ApiResponse<>(
                new Meta(code, message, RequestContextFilter.currentRequestId(), Instant.now(), replayed, null),
                data
        );
    }

    public static ApiResponse<Void> error(String code, String message, List<String> details) {
        List<String> cleanDetails = (details == null || details.isEmpty()) ? null : details;
        return new ApiResponse<>(
                new Meta(code, message, RequestContextFilter.currentRequestId(), Instant.now(), null, cleanDetails),
                null
        );
    }

    public ApiResponse<T> withReplayed(boolean replayed) {
        Meta m = this.meta;
        return new ApiResponse<>(
                new Meta(m.code(), m.message(), RequestContextFilter.currentRequestId(), m.timestamp(), replayed, m.details()),
                this.data
        );
    }
}
