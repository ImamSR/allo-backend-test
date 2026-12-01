/** Purpose: Bill group participant entity | Caller: BillGroup, SettlementCalculator | Deps: None | Public API: Participant record | Side Effects: None. */
package com.allobank.splitbill.domain.model;

import java.time.Instant;
import java.util.UUID;

public record Participant(
        UUID id,
        UUID groupId,
        String name,
        Instant createdAt
) {}
