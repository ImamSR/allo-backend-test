/** Purpose: User registration & JWT login use cases | Caller: AuthController | Deps: UserRepository, PasswordEncoder, JwtTokenService, AuditLogRepository | Public API: register, login | Side Effects: Postgres INSERT & audit log. */
package com.allobank.splitbill.application.usecase;

import com.allobank.splitbill.domain.exception.DomainException;
import com.allobank.splitbill.domain.exception.DomainException.ErrorCode;
import com.allobank.splitbill.domain.port.AuditLogRepository;
import com.allobank.splitbill.domain.port.AuditLogRepository.AuditEntry;
import com.allobank.splitbill.domain.port.UserRepository;
import com.allobank.splitbill.domain.port.UserRepository.UserAccount;
import com.allobank.splitbill.infrastructure.security.JwtTokenService;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthUseCase {

    private final UserRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtService;
    private final AuditLogRepository auditRepo;

    public record LoginResult(UUID userId, String username, String accessToken, long expiresIn) {}

    public AuthUseCase(UserRepository userRepo, PasswordEncoder passwordEncoder,
                       JwtTokenService jwtService, AuditLogRepository auditRepo) {
        this.userRepo = userRepo;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditRepo = auditRepo;
    }

    @Transactional
    public UserAccount register(String rawUsername, String rawPassword, String requestId) {
        String username = rawUsername.trim().toLowerCase(Locale.ROOT);
        if (userRepo.findByUsername(username).isPresent()) {
            throw new DomainException(ErrorCode.CONFLICT, "Username is already registered");
        }
        Instant now = Instant.now();
        UserAccount account = new UserAccount(UUID.randomUUID(), username, passwordEncoder.encode(rawPassword), now);
        try {
            userRepo.save(account);
        } catch (DataIntegrityViolationException ex) {
            throw new DomainException(ErrorCode.CONFLICT, "Username is already registered");
        }

        auditRepo.append(new AuditEntry(UUID.randomUUID(), requestId, account.id(), null,
                "USER_REGISTERED", "USER", account.id(), "SUCCESS", "username=" + username, now));
        return account;
    }

    @Transactional
    public LoginResult login(String rawUsername, String rawPassword, String requestId) {
        String username = rawUsername.trim().toLowerCase(Locale.ROOT);
        UserAccount user = userRepo.findByUsername(username)
                .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHORIZED, "Invalid username or password"));

        if (!passwordEncoder.matches(rawPassword, user.passwordHash())) {
            throw new DomainException(ErrorCode.UNAUTHORIZED, "Invalid username or password");
        }

        String token = jwtService.issueToken(user.id(), user.username());
        auditRepo.append(new AuditEntry(UUID.randomUUID(), requestId, user.id(), null,
                "USER_LOGIN", "USER", user.id(), "SUCCESS", "username=" + username, Instant.now()));
        return new LoginResult(user.id(), user.username(), token, jwtService.expirationSeconds());
    }
}
