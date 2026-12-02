/** Purpose: Spring Data JPA repo for participants | Caller: BillGroupRepositoryAdapter | Deps: ParticipantEntity | Public API: findByGroupIdOrderByCreatedAtAsc | Side Effects: DB I/O. */
package com.allobank.splitbill.infrastructure.persistence.jpa;

import com.allobank.splitbill.infrastructure.persistence.entity.ParticipantEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParticipantJpaRepository extends JpaRepository<ParticipantEntity, UUID> {
    List<ParticipantEntity> findByGroupIdOrderByCreatedAtAsc(UUID groupId);
}
