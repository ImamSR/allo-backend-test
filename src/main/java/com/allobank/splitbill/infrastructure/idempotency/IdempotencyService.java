/** Purpose: Atomic per-user idempotency replay & payload-hash guard | Caller: Financial POST controllers/use cases | Deps: IdempotencyJpaRepository, ObjectMapper | Public API: execute() | Side Effects: Postgres INSERT/SELECT. */
package com.allobank.splitbill.infrastructure.idempotency;

import com.allobank.splitbill.domain.exception.DomainException;
import com.allobank.splitbill.domain.exception.DomainException.ErrorCode;
import com.allobank.splitbill.infrastructure.persistence.entity.IdempotencyRecordEntity;
import com.allobank.splitbill.infrastructure.persistence.jpa.IdempotencyJpaRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IdempotencyService {

    // shortcut: idempotency_records grow unbounded; add 24h TTL purge job in production
    private static final Pattern KEY_PATTERN = Pattern.compile("^[A-Za-z0-9_\\-]{8,64}$");

    private final IdempotencyJpaRepository jpa;
    private final EntityManager em;
    private final ObjectMapper objectMapper;

    public record IdempotentResult<T>(int statusCode, T body, boolean replayed) {}

    public IdempotencyService(IdempotencyJpaRepository jpa, EntityManager em, ObjectMapper objectMapper) {
        this.jpa = jpa;
        this.em = em;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public <T> IdempotentResult<T> execute(
            UUID userId,
            String idempotencyKey,
            String endpoint,
            Object requestPayload,
            int successStatus,
            Class<T> responseType,
            Supplier<T> action
    ) {
        validateKey(idempotencyKey);
        String requestHash = sha256(serialize(requestPayload));

        Optional<IdempotencyRecordEntity> existing = jpa.findByUserIdAndIdempotencyKeyAndEndpoint(userId, idempotencyKey, endpoint);
        if (existing.isPresent()) {
            return replayOrThrow(existing.get(), requestHash, responseType);
        }

        T responseBody = action.get();
        String serializedResponse = serialize(responseBody);

        try {
            em.persist(new IdempotencyRecordEntity(
                    UUID.randomUUID(), userId, idempotencyKey, endpoint, requestHash,
                    (short) successStatus, serializedResponse, Instant.now()));
            em.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new DomainException(ErrorCode.CONFLICT, "Concurrent request with the same Idempotency-Key is already in progress");
        }

        return new IdempotentResult<>(successStatus, responseBody, false);
    }

    private <T> IdempotentResult<T> replayOrThrow(IdempotencyRecordEntity record, String requestHash, Class<T> responseType) {
        if (!record.getRequestHash().equals(requestHash)) {
            throw new DomainException(ErrorCode.IDEMPOTENCY_CONFLICT,
                    "Idempotency-Key was already used with a different request payload");
        }
        try {
            T body = objectMapper.readValue(record.getResponseBody(), responseType);
            return new IdempotentResult<>(record.getResponseStatus(), body, true);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to deserialize stored idempotency response", ex);
        }
    }

    private void validateKey(String key) {
        if (key == null || !KEY_PATTERN.matcher(key).matches()) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR,
                    "Idempotency-Key header is required and must be 8-64 alphanumeric/hyphen/underscore characters");
        }
    }

    private String serialize(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize JSON for idempotency", ex);
        }
    }

    private static String sha256(String input) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
