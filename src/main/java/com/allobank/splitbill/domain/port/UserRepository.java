/** Purpose: User account persistence port | Caller: Auth use cases | Deps: None | Public API: UserAccount, save, findByUsername, findById | Side Effects: None (interface). */
package com.allobank.splitbill.domain.port;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository {

    record UserAccount(UUID id, String username, String passwordHash, Instant createdAt) {}

    UserAccount save(UserAccount user);

    Optional<UserAccount> findByUsername(String username);

    Optional<UserAccount> findById(UUID id);
}
