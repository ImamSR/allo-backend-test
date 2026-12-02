/** Purpose: Stateless HS256 JWT issuer & verifier (Vault -> env -> ephemeral key) | Caller: AuthUseCase, JwtAuthenticationFilter | Deps: JJWT, CallbackSecretStore | Public API: issueToken, parseToken, expirationSeconds | Side Effects: Reads JWT_APP_SECRET from Vault if enabled. */
package com.allobank.splitbill.infrastructure.security;

import com.allobank.splitbill.domain.port.CallbackSecretStore;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {

    private static final Logger log = LoggerFactory.getLogger(JwtTokenService.class);

    private final SecretKey signingKey;
    private final long expirationSeconds;

    @Autowired
    public JwtTokenService(
            CallbackSecretStore secretStore,
            @Value("${app.jwt.vault-path:splitbill_kv_value}") String vaultPath,
            @Value("${app.jwt.vault-key:JWT_APP_SECRET}") String vaultKey,
            @Value("${app.jwt.secret:}") String configuredSecret,
            @Value("${app.jwt.expiration-seconds:3600}") long expirationSeconds
    ) {
        this(resolveSecret(secretStore, vaultPath, vaultKey, configuredSecret), expirationSeconds);
    }

    public JwtTokenService(String configuredSecret, long expirationSeconds) {
        this.expirationSeconds = expirationSeconds;
        if (configuredSecret == null || configuredSecret.isBlank()) {
            // shortcut: ephemeral key per process start when Vault & APP_JWT_SECRET are unset
            byte[] randomBytes = new byte[32];
            new SecureRandom().nextBytes(randomBytes);
            this.signingKey = Keys.hmacShaKeyFor(randomBytes);
            log.warn("JWT secret not found in Vault or env; generated ephemeral 256-bit JWT signing key");
        } else {
            byte[] keyBytes = configuredSecret.getBytes(StandardCharsets.UTF_8);
            if (keyBytes.length < 32) {
                throw new IllegalStateException("JWT secret must be at least 32 bytes for HS256");
            }
            this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        }
    }

    private static String resolveSecret(CallbackSecretStore secretStore, String vaultPath, String vaultKey, String envSecret) {
        if (secretStore != null && vaultPath != null && !vaultPath.isBlank()) {
            try {
                Optional<String> fromVault = secretStore.resolveField(vaultPath, vaultKey);
                if (fromVault.isPresent() && !fromVault.get().isBlank()) {
                    log.info("Loaded '{}' from Vault path '{}'", vaultKey, vaultPath);
                    return fromVault.get();
                }
            } catch (Exception ex) {
                log.warn("Could not read '{}' from Vault path '{}': {}", vaultKey, vaultPath, ex.getMessage());
            }
        }
        return envSecret;
    }

    public String issueToken(UUID userId, String username) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(userId.toString())
                .claim("username", username)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expirationSeconds)))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public Optional<AuthenticatedUser> parseToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            UUID userId = UUID.fromString(claims.getSubject());
            String username = claims.get("username", String.class);
            return Optional.of(new AuthenticatedUser(userId, username));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public long expirationSeconds() {
        return expirationSeconds;
    }
}
