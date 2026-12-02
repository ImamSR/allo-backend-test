/** Purpose: BillGroupRepository JPA adapter (2 flat queries, no N+1) | Caller: Group/Ledger use cases | Deps: BillGroupJpaRepository, ParticipantJpaRepository | Public API: save, findById | Side Effects: Postgres I/O. */
package com.allobank.splitbill.infrastructure.persistence.adapter;

import com.allobank.splitbill.domain.model.BillGroup;
import com.allobank.splitbill.domain.model.Participant;
import com.allobank.splitbill.domain.port.BillGroupRepository;
import com.allobank.splitbill.infrastructure.persistence.entity.BillGroupEntity;
import com.allobank.splitbill.infrastructure.persistence.entity.ParticipantEntity;
import com.allobank.splitbill.infrastructure.persistence.jpa.BillGroupJpaRepository;
import com.allobank.splitbill.infrastructure.persistence.jpa.ParticipantJpaRepository;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class BillGroupRepositoryAdapter implements BillGroupRepository {

    private final BillGroupJpaRepository groupJpa;
    private final ParticipantJpaRepository participantJpa;
    private final EntityManager em;

    public BillGroupRepositoryAdapter(BillGroupJpaRepository groupJpa, ParticipantJpaRepository participantJpa, EntityManager em) {
        this.groupJpa = groupJpa;
        this.participantJpa = participantJpa;
        this.em = em;
    }

    @Override
    public BillGroup save(BillGroup group) {
        em.persist(new BillGroupEntity(
                group.id(), group.ownerId(), group.name(), group.currency(),
                group.callbackUrl(), group.callbackSecretRef(), group.createdAt()));
        for (Participant p : group.participants()) {
            em.persist(new ParticipantEntity(p.id(), p.groupId(), p.name(), p.createdAt()));
        }
        em.flush();
        return group;
    }

    @Override
    public Optional<BillGroup> findById(UUID groupId) {
        return groupJpa.findById(groupId).map(g -> {
            List<Participant> members = participantJpa.findByGroupIdOrderByCreatedAtAsc(groupId).stream()
                    .map(p -> new Participant(p.getId(), p.getGroupId(), p.getName(), p.getCreatedAt()))
                    .toList();
            return new BillGroup(g.getId(), g.getOwnerId(), g.getName(), g.getCurrency(),
                    g.getCallbackUrl(), g.getCallbackSecretRef(), members, g.getCreatedAt());
        });
    }
}
