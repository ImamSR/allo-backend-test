/** Purpose: JPA entity for expense_splits table | Caller: ExpenseSplitJpaRepository | Deps: Jakarta Persistence | Public API: ExpenseSplitEntity getters | Side Effects: Maps expense_splits table. */
package com.allobank.splitbill.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "expense_splits")
public class ExpenseSplitEntity {

    @Id
    private UUID id;

    @Column(name = "expense_id", nullable = false)
    private UUID expenseId;

    @Column(name = "group_id", nullable = false)
    private UUID groupId;

    @Column(name = "participant_id", nullable = false)
    private UUID participantId;

    @Column(name = "share_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal shareAmount;

    @Column(name = "share_percentage", precision = 5, scale = 2)
    private BigDecimal sharePercentage;

    protected ExpenseSplitEntity() {}

    public ExpenseSplitEntity(UUID id, UUID expenseId, UUID groupId, UUID participantId, BigDecimal shareAmount, BigDecimal sharePercentage) {
        this.id = id;
        this.expenseId = expenseId;
        this.groupId = groupId;
        this.participantId = participantId;
        this.shareAmount = shareAmount;
        this.sharePercentage = sharePercentage;
    }

    public UUID getId() { return id; }
    public UUID getExpenseId() { return expenseId; }
    public UUID getGroupId() { return groupId; }
    public UUID getParticipantId() { return participantId; }
    public BigDecimal getShareAmount() { return shareAmount; }
    public BigDecimal getSharePercentage() { return sharePercentage; }
}
