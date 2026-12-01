/** Purpose: BillGroup aggregate root with BOLA & membership invariants | Caller: UseCases, Repositories | Deps: Participant, DomainException | Public API: create, assertOwnedBy, requireParticipant | Side Effects: None. */
package com.allobank.splitbill.domain.model;

import com.allobank.splitbill.domain.exception.DomainException;
import com.allobank.splitbill.domain.exception.DomainException.ErrorCode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public record BillGroup(
        UUID id,
        UUID ownerId,
        String name,
        String currency,
        String callbackUrl,
        String callbackSecretRef,
        List<Participant> participants,
        Instant createdAt
) {

    public static final int MAX_PARTICIPANTS = 100;

    public static BillGroup create(
            UUID ownerId,
            String name,
            String currency,
            List<String> participantNames,
            String callbackUrl,
            String callbackSecretRef,
            Instant now
    ) {
        if (name == null || name.isBlank()) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Group name is required");
        }
        String normalizedCurrency = (currency == null || currency.isBlank()) ? "IDR" : currency.trim().toUpperCase();
        Money.zero(normalizedCurrency);

        if (participantNames == null || participantNames.size() < 2) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "A bill group requires at least 2 participants");
        }
        if (participantNames.size() > MAX_PARTICIPANTS) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Participants cannot exceed " + MAX_PARTICIPANTS);
        }

        UUID groupId = UUID.randomUUID();
        Set<String> seen = new HashSet<>();
        List<Participant> members = new ArrayList<>(participantNames.size());
        for (String raw : participantNames) {
            String trimmed = raw == null ? "" : raw.trim();
            if (trimmed.isEmpty()) {
                throw new DomainException(ErrorCode.VALIDATION_ERROR, "Participant name cannot be blank");
            }
            if (!seen.add(trimmed.toLowerCase())) {
                throw new DomainException(ErrorCode.VALIDATION_ERROR, "Duplicate participant name: " + trimmed);
            }
            members.add(new Participant(UUID.randomUUID(), groupId, trimmed, now));
        }

        return new BillGroup(groupId, ownerId, name.trim(), normalizedCurrency, callbackUrl, callbackSecretRef, List.copyOf(members), now);
    }

    public void assertOwnedBy(UUID actorUserId) {
        if (actorUserId == null || !this.ownerId.equals(actorUserId)) {
            throw new DomainException(ErrorCode.FORBIDDEN, "You are not authorized to access this bill group");
        }
    }

    public Participant requireParticipant(UUID participantId) {
        return participants.stream()
                .filter(p -> p.id().equals(participantId))
                .findFirst()
                .orElseThrow(() -> new DomainException(ErrorCode.VALIDATION_ERROR, "Participant does not belong to group: " + participantId));
    }
}
