/** Purpose: Spring Data JPA repo for expenses with flat GROUP BY sum | Caller: LedgerRepositoryAdapter | Deps: ExpenseEntity | Public API: sumPaidByParticipant, findByGroupIdOrderByCreatedAtDesc | Side Effects: DB I/O. */
package com.allobank.splitbill.infrastructure.persistence.jpa;

import com.allobank.splitbill.infrastructure.persistence.entity.ExpenseEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExpenseJpaRepository extends JpaRepository<ExpenseEntity, UUID> {

    @Query("SELECT e.paidByParticipantId, SUM(e.amount) FROM ExpenseEntity e WHERE e.groupId = :groupId GROUP BY e.paidByParticipantId")
    List<Object[]> sumPaidByParticipant(@Param("groupId") UUID groupId);

    List<ExpenseEntity> findByGroupIdOrderByCreatedAtDesc(UUID groupId);
}
