/** Purpose: Spring Data JPA repo for payments with flat GROUP BY sums | Caller: LedgerRepositoryAdapter | Deps: PaymentEntity | Public API: sumSettled*, findByGroupIdOrderByCreatedAtDesc | Side Effects: DB I/O. */
package com.allobank.splitbill.infrastructure.persistence.jpa;

import com.allobank.splitbill.infrastructure.persistence.entity.PaymentEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentJpaRepository extends JpaRepository<PaymentEntity, UUID> {

    @Query("SELECT p.fromParticipantId, SUM(p.amount) FROM PaymentEntity p WHERE p.groupId = :groupId GROUP BY p.fromParticipantId")
    List<Object[]> sumSettledPaidByParticipant(@Param("groupId") UUID groupId);

    @Query("SELECT p.toParticipantId, SUM(p.amount) FROM PaymentEntity p WHERE p.groupId = :groupId GROUP BY p.toParticipantId")
    List<Object[]> sumSettledReceivedByParticipant(@Param("groupId") UUID groupId);

    List<PaymentEntity> findByGroupIdOrderByCreatedAtDesc(UUID groupId);
}
