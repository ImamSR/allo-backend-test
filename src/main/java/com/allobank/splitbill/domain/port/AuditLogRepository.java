/** Purpose: Append-only audit log port | Caller: Use cases & security filters | Deps: None | Public API: AuditEntry, append, findByGroup | Side Effects: None (interface). */
package com.allobank.splitbill.domain.port;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AuditLogRepository {

    record AuditEntry(
            UUID id,
            String requestId,
            UUID actorUserId,
            UUID groupId,
            String action,
            String resourceType,
            UUID resourceId,
            String outcome,
            String details,
            Instant createdAt
    ) {}

    void append(AuditEntry entry);

    List<AuditEntry> findByGroup(UUID groupId);
}
