/** Purpose: HashiCorp Vault KV v2 secret store adapter | Caller: CreateBillGroupUseCase, CallbackDispatcher | Deps: Spring RestClient, Vault HTTP API | Public API: store, resolve | Side Effects: HTTP calls to Vault. */
package com.allobank.splitbill.infrastructure.vault;

import com.allobank.splitbill.domain.port.CallbackSecretStore;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Component
@ConditionalOnProperty(name = "app.vault.enabled", havingValue = "true")
public class HashiCorpVaultSecretStore implements CallbackSecretStore {

    private final RestClient restClient;
    private final String kvMount;

    public HashiCorpVaultSecretStore(
            @Value("${app.vault.uri}") String vaultUri,
            @Value("${app.vault.token}") String vaultToken,
            @Value("${app.vault.kv-mount:splitbill_kv}") String kvMount
    ) {
        if (vaultToken == null || vaultToken.isBlank()) {
            throw new IllegalStateException("APP_VAULT_TOKEN must be set when APP_VAULT_ENABLED=true");
        }
        this.kvMount = kvMount;
        this.restClient = RestClient.builder()
                .baseUrl(vaultUri)
                .defaultHeader("X-Vault-Token", vaultToken)
                .build();
    }

    @Override
    public void store(String secretRef, String secret) {
        restClient.post()
                .uri("/v1/{mount}/data/{path}", kvMount, secretRef)
                .body(Map.of("data", Map.of("secret", secret)))
                .retrieve()
                .toBodilessEntity();
    }

    @Override
    public Optional<String> resolve(String secretRef) {
        return resolveField(secretRef, "secret");
    }

    @Override
    @SuppressWarnings("unchecked")
    public Optional<String> resolveField(String path, String field) {
        try {
            Map<String, Object> body = restClient.get()
                    .uri("/v1/{mount}/data/{path}", kvMount, path)
                    .retrieve()
                    .body(Map.class);
            if (body == null) {
                return Optional.empty();
            }
            Map<String, Object> outerData = (Map<String, Object>) body.get("data");
            if (outerData == null) {
                return Optional.empty();
            }
            Map<String, Object> innerData = (Map<String, Object>) outerData.get("data");
            if (innerData == null) {
                return Optional.empty();
            }
            Object value = innerData.get(field);
            return value == null ? Optional.empty() : Optional.of(value.toString());
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        }
    }
}
