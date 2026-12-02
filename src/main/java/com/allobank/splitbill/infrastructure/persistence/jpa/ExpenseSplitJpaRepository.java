/** Purpose: Spring Data JPA repo for expense_splits with flat GROUP BY sum | Caller: LedgerRepositoryAdapter | Deps: ExpenseSplitEntity | Public API: sumShareByParticipant, findByGroupId | Side Effects: DB I/O. */
package com.allobank.splitbill.infrastructure.persistence.jpa;

import com.allobank.splitbill.infrastructure.persistence.entity.ExpenseSplitEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExpenseSplitJpaRepository extends JpaRepository<ExpenseSplitEntity, UUID> {

    @Query("SELECT s.participantId, SUM(s.shareAmount) FROM ExpenseSplitEntity s WHERE s.groupId = :groupId GROUP BY s.participantId")
    List<Object[]> sumShareByParticipant(@Param("groupId") UUID groupId);

    List<ExpenseSplitEntity> findByGroupId(UUID groupId);
}
