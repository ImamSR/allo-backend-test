/** Purpose: Authenticated principal record stored in SecurityContext | Caller: JwtAuthenticationFilter, Controllers | Deps: None | Public API: userId(), username() | Side Effects: None. */
package com.allobank.splitbill.infrastructure.security;

import java.util.UUID;

public record AuthenticatedUser(UUID userId, String username) {}
