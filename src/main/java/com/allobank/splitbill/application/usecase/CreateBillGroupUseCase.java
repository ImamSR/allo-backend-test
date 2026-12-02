/** Purpose: Create bill group & store optional callback secret in Vault | Caller: BillGroupController | Deps: BillGroupRepository, CallbackSecretStore, CallbackUrlValidator, AuditLogRepository | Public API: execute() | Side Effects: Postgres INSERT & Vault write. */
package com.allobank.splitbill.application.usecase;

import com.allobank.splitbill.domain.model.BillGroup;
import com.allobank.splitbill.domain.port.AuditLogRepository;
import com.allobank.splitbill.domain.port.AuditLogRepository.AuditEntry;
import com.allobank.splitbill.domain.port.BillGroupRepository;
import com.allobank.splitbill.domain.port.CallbackSecretStore;
import com.allobank.splitbill.infrastructure.callback.CallbackUrlValidator;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CreateBillGroupUseCase {

    private final BillGroupRepository groupRepo;
    private final CallbackSecretStore secretStore;
    private final CallbackUrlValidator urlValidator;
    private final AuditLogRepository auditRepo;
    private final SecureRandom secureRandom = new SecureRandom();

    public record Command(UUID ownerId, String name, String currency, List<String> participants,
                          String callbackUrl, String callbackSecret, String requestId) {}

    public CreateBillGroupUseCase(BillGroupRepository groupRepo, CallbackSecretStore secretStore,
                                  CallbackUrlValidator urlValidator, AuditLogRepository auditRepo) {
        this.groupRepo = groupRepo;
        this.secretStore = secretStore;
        this.urlValidator = urlValidator;
        this.auditRepo = auditRepo;
    }

    @Transactional
    public BillGroup execute(Command cmd) {
        String cleanCallbackUrl = null;
        if (cmd.callbackUrl() != null && !cmd.callbackUrl().isBlank()) {
            cleanCallbackUrl = urlValidator.validate(cmd.callbackUrl()).toString();
        }

        Instant now = Instant.now();
        // Create group first to bind deterministic Vault ref to groupId
        BillGroup draft = BillGroup.create(cmd.ownerId(), cmd.name(), cmd.currency(), cmd.participants(), cleanCallbackUrl, null, now);
        String secretRef = null;
        if (cleanCallbackUrl != null) {
            secretRef = "splitbill/callbacks/" + draft.id();
            String secret = (cmd.callbackSecret() != null && !cmd.callbackSecret().isBlank())
                    ? cmd.callbackSecret().trim()
                    : generateSecret();
            secretStore.store(secretRef, secret);
        }

        BillGroup group = new BillGroup(draft.id(), draft.ownerId(), draft.name(), draft.currency(),
                draft.callbackUrl(), secretRef, draft.participants(), draft.createdAt());
        groupRepo.save(group);

        auditRepo.append(new AuditEntry(UUID.randomUUID(), cmd.requestId(), cmd.ownerId(), group.id(),
                "GROUP_CREATED", "BILL_GROUP", group.id(), "SUCCESS",
                "participants=" + group.participants().size() + ",currency=" + group.currency(), now));
        return group;
    }

    private String generateSecret() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
