/** Purpose: Secret store port for callback HMAC keys (Vault or fallback) | Caller: CreateBillGroupUseCase, CallbackDispatcher | Deps: None | Public API: store, resolve | Side Effects: None (interface). */
package com.allobank.splitbill.domain.port;

import java.util.Optional;

public interface CallbackSecretStore {

    void store(String secretRef, String secret);

    Optional<String> resolve(String secretRef);
}
