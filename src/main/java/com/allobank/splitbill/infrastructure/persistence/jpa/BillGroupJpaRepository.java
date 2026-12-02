/** Purpose: Spring Data JPA repo for bill_groups | Caller: BillGroupRepositoryAdapter | Deps: BillGroupEntity | Public API: JpaRepository methods | Side Effects: DB I/O. */
package com.allobank.splitbill.infrastructure.persistence.jpa;

import com.allobank.splitbill.infrastructure.persistence.entity.BillGroupEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BillGroupJpaRepository extends JpaRepository<BillGroupEntity, UUID> {}
