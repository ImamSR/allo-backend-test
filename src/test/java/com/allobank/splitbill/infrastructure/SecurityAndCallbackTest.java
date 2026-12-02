/** Purpose: Unit tests for OWASP API7 SSRF guard, HMAC signing, and JWT auth | Caller: Maven Surefire | Deps: JUnit 5, infra security/callback classes | Public API: Test methods | Side Effects: None. */
package com.allobank.splitbill.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.allobank.splitbill.domain.exception.DomainException;
import com.allobank.splitbill.domain.exception.DomainException.ErrorCode;
import com.allobank.splitbill.infrastructure.callback.CallbackUrlValidator;
import com.allobank.splitbill.infrastructure.callback.TransactionCallbackDispatcher;
import com.allobank.splitbill.infrastructure.security.AuthenticatedUser;
import com.allobank.splitbill.infrastructure.security.JwtTokenService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SecurityAndCallbackTest {

    @Test
    void callbackValidatorBlocksHttpAndPrivateSsrfTargets() {
        CallbackUrlValidator validator = new CallbackUrlValidator(false);

        assertBlocked(validator, "http://example.com/webhook");
        assertBlocked(validator, "https://127.0.0.1/hook");
        assertBlocked(validator, "https://localhost/hook");
        assertBlocked(validator, "https://169.254.169.254/latest/meta-data/");
        assertBlocked(validator, "https://10.0.0.1/internal");
        assertBlocked(validator, "https://192.168.1.10/internal");
        assertBlocked(validator, "https://user:pass@example.com/hook");
    }

    @Test
    void hmacSignatureIsDeterministicHex() {
        String sig1 = TransactionCallbackDispatcher.hmacSha256("super-secret-key", "2026-12-01T00:00:00Z.{\"ok\":true}");
        String sig2 = TransactionCallbackDispatcher.hmacSha256("super-secret-key", "2026-12-01T00:00:00Z.{\"ok\":true}");
        assertEquals(64, sig1.length());
        assertEquals(sig1, sig2);
    }

    @Test
    void jwtServiceIssuesValidatesAndRejectsTamperedToken() {
        JwtTokenService jwt = new JwtTokenService("test-secret-key-at-least-32-bytes-long!!", 3600);
        UUID userId = UUID.randomUUID();
        String token = jwt.issueToken(userId, "imamsr");

        Optional<AuthenticatedUser> parsed = jwt.parseToken(token);
        assertTrue(parsed.isPresent());
        assertEquals(userId, parsed.get().userId());
        assertEquals("imamsr", parsed.get().username());

        assertTrue(jwt.parseToken(token + "tampered").isEmpty());
    }

    private static void assertBlocked(CallbackUrlValidator validator, String url) {
        DomainException ex = assertThrows(DomainException.class, () -> validator.validate(url));
        assertEquals(ErrorCode.INVALID_CALLBACK_URL, ex.errorCode());
    }
}
