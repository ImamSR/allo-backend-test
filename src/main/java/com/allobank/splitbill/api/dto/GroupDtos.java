/** Purpose: Validated bill group request/response DTOs | Caller: BillGroupController | Deps: Jakarta Validation | Public API: CreateGroupRequest, GroupResponse, ParticipantDto | Side Effects: None. */
package com.allobank.splitbill.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class GroupDtos {

    private GroupDtos() {}

    public record CreateGroupRequest(
            @NotBlank @Size(max = 120) String name,
            @Pattern(regexp = "^[A-Za-z]{3}$") String currency,
            @NotEmpty @Size(min = 2, max = 100) List<@NotBlank @Size(max = 100) String> participants,
            @Size(max = 512) String callbackUrl,
            @Size(min = 16, max = 128) String callbackSecret
    ) {}

    public record ParticipantDto(UUID participantId, String name) {}

    public record GroupResponse(
            UUID groupId,
            String name,
            String currency,
            boolean callbackEnabled,
            List<ParticipantDto> participants,
            Instant createdAt
    ) {}
}
