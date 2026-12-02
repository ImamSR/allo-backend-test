/** Purpose: Validated auth request/response DTOs | Caller: AuthController | Deps: Jakarta Validation | Public API: RegisterRequest, LoginRequest, UserResponse, LoginResponse | Side Effects: None. */
package com.allobank.splitbill.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank @Size(min = 3, max = 64) @Pattern(regexp = "^[A-Za-z0-9_.-]+$") String username,
            @NotBlank @Size(min = 8, max = 72) String password
    ) {}

    public record LoginRequest(
            @NotBlank @Size(min = 3, max = 64) String username,
            @NotBlank @Size(min = 8, max = 72) String password
    ) {}

    public record UserResponse(UUID userId, String username, Instant createdAt) {}

    public record LoginResponse(UUID userId, String username, String tokenType, String accessToken, long expiresIn) {}
}
