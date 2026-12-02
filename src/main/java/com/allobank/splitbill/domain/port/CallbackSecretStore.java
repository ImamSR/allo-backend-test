/** Purpose: Secret store port for Vault/fallback secrets | Caller: CreateBillGroupUseCase, CallbackDispatcher, JwtTokenService | Deps: None | Public API: store, resolve, resolveField | Side Effects: None (interface). */
package com.allobank.splitbill.domain.port;

import java.util.Optional;

public interface CallbackSecretStore {

    void store(String secretRef, String secret);

    Optional<String> resolve(String secretRef);

    default Optional<String> resolveField(String path, String field) {
        return resolve(path);
    }
}
