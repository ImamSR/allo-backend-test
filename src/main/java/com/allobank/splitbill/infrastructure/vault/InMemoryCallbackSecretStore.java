/** Purpose: In-memory fallback secret store when Vault is disabled | Caller: CreateBillGroupUseCase, CallbackDispatcher | Deps: None | Public API: store, resolve | Side Effects: In-memory map only (non-persistent). */
package com.allobank.splitbill.infrastructure.vault;

import com.allobank.splitbill.domain.port.CallbackSecretStore;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.vault.enabled", havingValue = "false", matchIfMissing = true)
public class InMemoryCallbackSecretStore implements CallbackSecretStore {

    // shortcut: non-persistent fallback when Vault is disabled; enable APP_VAULT_ENABLED=true in Docker/prod
    private final ConcurrentHashMap<String, String> store = new ConcurrentHashMap<>();

    @Override
    public void store(String secretRef, String secret) {
        store.put(secretRef, secret);
    }

    @Override
    public Optional<String> resolve(String secretRef) {
        return Optional.ofNullable(store.get(secretRef));
    }
}
