/** Purpose: Authenticated REST controller for groups, expenses, payments, settlements, and ledger | Caller: HTTP /api/v1/groups/** | Deps: Use cases, IdempotencyService | Public API: createGroup, addExpense, recordPayment, getSettlement, getLedger | Side Effects: Transactional DB writes, Vault secret store, async callbacks. */
package com.allobank.splitbill.api.controller;

import com.allobank.splitbill.api.dto.ApiResponse;
import com.allobank.splitbill.api.dto.ApiResponse.MoneyDto;
import com.allobank.splitbill.api.dto.GroupDtos.CreateGroupRequest;
import com.allobank.splitbill.api.dto.GroupDtos.GroupResponse;
import com.allobank.splitbill.api.dto.GroupDtos.ParticipantDto;
import com.allobank.splitbill.api.dto.TransactionDtos.AddExpenseRequest;
import com.allobank.splitbill.api.dto.TransactionDtos.AuditLogDto;
import com.allobank.splitbill.api.dto.TransactionDtos.ExpenseResponse;
import com.allobank.splitbill.api.dto.TransactionDtos.ExpenseSplitDto;
import com.allobank.splitbill.api.dto.TransactionDtos.LedgerResponse;
import com.allobank.splitbill.api.dto.TransactionDtos.ParticipantBalanceDto;
import com.allobank.splitbill.api.dto.TransactionDtos.PaymentResponse;
import com.allobank.splitbill.api.dto.TransactionDtos.RecordPaymentRequest;
import com.allobank.splitbill.api.dto.TransactionDtos.SettlementResponse;
import com.allobank.splitbill.api.dto.TransactionDtos.SettlementTransferDto;
import com.allobank.splitbill.application.usecase.AddExpenseUseCase;
import com.allobank.splitbill.application.usecase.CalculateSettlementUseCase;
import com.allobank.splitbill.application.usecase.CreateBillGroupUseCase;
import com.allobank.splitbill.application.usecase.GetLedgerUseCase;
import com.allobank.splitbill.application.usecase.RecordPaymentUseCase;
import com.allobank.splitbill.domain.model.BillGroup;
import com.allobank.splitbill.domain.model.Expense;
import com.allobank.splitbill.domain.model.Payment;
import com.allobank.splitbill.domain.model.SettlementSummary;
import com.allobank.splitbill.infrastructure.idempotency.IdempotencyService;
import com.allobank.splitbill.infrastructure.security.AuthenticatedUser;
import com.allobank.splitbill.infrastructure.security.RequestContextFilter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/groups")
@SecurityRequirement(name = "BearerAuth")
public class BillGroupController {

    private final CreateBillGroupUseCase createGroupUseCase;
    private final AddExpenseUseCase addExpenseUseCase;
    private final RecordPaymentUseCase recordPaymentUseCase;
    private final CalculateSettlementUseCase settlementUseCase;
    private final GetLedgerUseCase ledgerUseCase;
    private final IdempotencyService idempotencyService;

    public BillGroupController(
            CreateBillGroupUseCase createGroupUseCase,
            AddExpenseUseCase addExpenseUseCase,
            RecordPaymentUseCase recordPaymentUseCase,
            CalculateSettlementUseCase settlementUseCase,
            GetLedgerUseCase ledgerUseCase,
            IdempotencyService idempotencyService
    ) {
        this.createGroupUseCase = createGroupUseCase;
        this.addExpenseUseCase = addExpenseUseCase;
        this.recordPaymentUseCase = recordPaymentUseCase;
        this.settlementUseCase = settlementUseCase;
        this.ledgerUseCase = ledgerUseCase;
        this.idempotencyService = idempotencyService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<GroupResponse>> createGroup(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateGroupRequest req
    ) {
        var result = idempotencyService.execute(
                user.userId(),
                idempotencyKey,
                "POST:/api/v1/groups",
                req,
                201,
                GroupResponse.class,
                () -> {
                    BillGroup group = createGroupUseCase.execute(new CreateBillGroupUseCase.Command(
                            user.userId(), req.name(), req.currency(), req.participants(),
                            req.callbackUrl(), req.callbackSecret(), RequestContextFilter.currentRequestId()));
                    List<ParticipantDto> members = group.participants().stream()
                            .map(p -> new ParticipantDto(p.id(), p.name()))
                            .toList();
                    return new GroupResponse(group.id(), group.name(), group.currency(),
                            group.callbackUrl() != null, members, group.createdAt());
                }
        );

        return ResponseEntity.status(result.statusCode())
                .header("Idempotency-Replayed", String.valueOf(result.replayed()))
                .body(ApiResponse.idempotent("GROUP_CREATED", "Bill group created.", result.body(), result.replayed()));
    }

    @PostMapping("/{groupId}/expenses")
    public ResponseEntity<ApiResponse<ExpenseResponse>> addExpense(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody AddExpenseRequest req
    ) {
        var result = idempotencyService.execute(
                user.userId(),
                idempotencyKey,
                "POST:/api/v1/groups/" + groupId + "/expenses",
                req,
                201,
                ExpenseResponse.class,
                () -> {
                    var res = addExpenseUseCase.execute(new AddExpenseUseCase.Command(
                            user.userId(), groupId, req.paidByParticipantId(), req.description(),
                            req.amount(), req.splitType(), req.participantIds(),
                            req.exactShares(), req.percentages(), RequestContextFilter.currentRequestId()));
                    return toExpenseResponse(res.expense(), res.currency());
                }
        );

        return ResponseEntity.status(result.statusCode())
                .header("Idempotency-Replayed", String.valueOf(result.replayed()))
                .body(ApiResponse.idempotent("EXPENSE_RECORDED", "Expense recorded.", result.body(), result.replayed()));
    }

    @PostMapping("/{groupId}/payments")
    public ResponseEntity<ApiResponse<PaymentResponse>> recordPayment(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody RecordPaymentRequest req
    ) {
        var result = idempotencyService.execute(
                user.userId(),
                idempotencyKey,
                "POST:/api/v1/groups/" + groupId + "/payments",
                req,
                201,
                PaymentResponse.class,
                () -> {
                    var res = recordPaymentUseCase.execute(new RecordPaymentUseCase.Command(
                            user.userId(), groupId, req.fromParticipantId(), req.toParticipantId(),
                            req.amount(), req.note(), RequestContextFilter.currentRequestId()));
                    return toPaymentResponse(res.payment(), res.currency());
                }
        );

        return ResponseEntity.status(result.statusCode())
                .header("Idempotency-Replayed", String.valueOf(result.replayed()))
                .body(ApiResponse.idempotent("PAYMENT_COMPLETED", "Payment recorded.", result.body(), result.replayed()));
    }

    @GetMapping("/{groupId}/settlement")
    public ResponseEntity<ApiResponse<SettlementResponse>> getSettlement(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId
    ) {
        SettlementSummary summary = settlementUseCase.execute(user.userId(), groupId);
        String currency = summary.currency();

        List<ParticipantBalanceDto> balances = summary.balances().stream()
                .map(b -> new ParticipantBalanceDto(
                        b.participantId(), b.participantName(),
                        MoneyDto.of(b.totalPaid(), currency),
                        MoneyDto.of(b.totalShare(), currency),
                        MoneyDto.of(b.totalSettledPaid(), currency),
                        MoneyDto.of(b.totalSettledReceived(), currency),
                        MoneyDto.of(b.netBalance(), currency)))
                .toList();

        List<SettlementTransferDto> transfers = summary.transfers().stream()
                .map(t -> new SettlementTransferDto(
                        t.fromParticipantId(), t.fromParticipantName(),
                        t.toParticipantId(), t.toParticipantName(),
                        MoneyDto.of(t.amount(), currency)))
                .toList();

        var data = new SettlementResponse(
                summary.groupId(),
                summary.groupName(),
                MoneyDto.of(summary.totalExpenses(), currency),
                summary.serviceCharge().percentage(),
                summary.serviceCharge().amount().toPlainString(),
                balances,
                transfers
        );
        return ResponseEntity.ok(ApiResponse.ok("SETTLEMENT_RETRIEVED", "Settlement summary retrieved.", data));
    }

    @GetMapping("/{groupId}/ledger")
    public ResponseEntity<ApiResponse<LedgerResponse>> getLedger(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID groupId
    ) {
        GetLedgerUseCase.LedgerView view = ledgerUseCase.execute(user.userId(), groupId);
        String currency = view.group().currency();

        List<ExpenseResponse> expenses = view.expenses().stream()
                .map(e -> toExpenseResponse(e, currency))
                .toList();
        List<PaymentResponse> payments = view.payments().stream()
                .map(p -> toPaymentResponse(p, currency))
                .toList();
        List<AuditLogDto> audits = view.auditLogs().stream()
                .map(a -> new AuditLogDto(a.id(), a.requestId(), a.actorUserId(), a.action(),
                        a.resourceType(), a.resourceId(), a.outcome(), a.details(), a.createdAt()))
                .toList();

        var data = new LedgerResponse(view.group().id(), view.group().name(), currency, expenses, payments, audits);
        return ResponseEntity.ok(ApiResponse.ok("LEDGER_RETRIEVED", "Group ledger retrieved.", data));
    }

    private static ExpenseResponse toExpenseResponse(Expense e, String currency) {
        List<ExpenseSplitDto> splits = e.splits().stream()
                .map(s -> new ExpenseSplitDto(s.participantId(), MoneyDto.of(s.shareAmount(), currency), s.sharePercentage()))
                .toList();
        return new ExpenseResponse(e.id(), e.groupId(), e.paidByParticipantId(), e.description(),
                e.splitType(), e.status(), MoneyDto.of(e.amount(), currency), splits, e.completedAt());
    }

    private static PaymentResponse toPaymentResponse(Payment p, String currency) {
        return new PaymentResponse(p.id(), p.groupId(), p.fromParticipantId(), p.toParticipantId(),
                p.status(), MoneyDto.of(p.amount(), currency), p.note(), p.completedAt());
    }
}
