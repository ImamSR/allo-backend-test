/** Purpose: Validated expense, payment, settlement, and ledger DTOs | Caller: BillGroupController | Deps: Jakarta Validation, ApiResponse.MoneyDto | Public API: Request/Response records | Side Effects: None. */
package com.allobank.splitbill.api.dto;

import com.allobank.splitbill.api.dto.ApiResponse.MoneyDto;
import com.allobank.splitbill.domain.model.SplitType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class TransactionDtos {

    private TransactionDtos() {}

    public record AddExpenseRequest(
            @NotNull UUID paidByParticipantId,
            @NotBlank @Size(max = 255) String description,
            @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            SplitType splitType,
            List<UUID> participantIds,
            Map<UUID, BigDecimal> exactShares,
            Map<UUID, BigDecimal> percentages
    ) {}

    public record ExpenseSplitDto(UUID participantId, MoneyDto shareAmount, BigDecimal sharePercentage) {}

    public record ExpenseResponse(
            UUID expenseId,
            UUID groupId,
            UUID paidByParticipantId,
            String description,
            SplitType splitType,
            String status,
            MoneyDto amount,
            List<ExpenseSplitDto> splits,
            Instant completedAt
    ) {}

    public record RecordPaymentRequest(
            @NotNull UUID fromParticipantId,
            @NotNull UUID toParticipantId,
            @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            @Size(max = 255) String note
    ) {}

    public record PaymentResponse(
            UUID paymentId,
            UUID groupId,
            UUID fromParticipantId,
            UUID toParticipantId,
            String status,
            MoneyDto amount,
            String note,
            Instant completedAt
    ) {}

    public record ParticipantBalanceDto(
            UUID participantId,
            String participantName,
            MoneyDto totalPaid,
            MoneyDto totalShare,
            MoneyDto totalSettledPaid,
            MoneyDto totalSettledReceived,
            MoneyDto netBalance
    ) {}

    public record SettlementTransferDto(
            UUID fromParticipantId,
            String fromParticipantName,
            UUID toParticipantId,
            String toParticipantName,
            MoneyDto amount
    ) {}

    public record SettlementResponse(
            UUID groupId,
            String groupName,
            MoneyDto totalExpenses,
            int serviceChargePct,
            String serviceChargeAmount,
            List<ParticipantBalanceDto> balances,
            List<SettlementTransferDto> transfers
    ) {}

    public record AuditLogDto(
            UUID auditId,
            String requestId,
            UUID actorUserId,
            String action,
            String resourceType,
            UUID resourceId,
            String outcome,
            String details,
            Instant createdAt
    ) {}

    public record LedgerResponse(
            UUID groupId,
            String groupName,
            String currency,
            List<ExpenseResponse> expenses,
            List<PaymentResponse> payments,
            List<AuditLogDto> auditLogs
    ) {}
}
