package com.coursehub.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

@Service
public class RefreshTokenService {

    private static final Duration TOKEN_LIFETIME = Duration.ofDays(7);
    private static final int TOKEN_BYTES = 32;

    private final ConcurrentHashMap<String, StoredToken> tokens = new ConcurrentHashMap<>();
    private final SecureRandom secureRandom = new SecureRandom();
    private final Clock clock;

    public RefreshTokenService(Clock clock) {
        this.clock = clock;
    }

    public IssuedToken issue(UUID accountId) {
        Instant now = clock.instant();
        tokens.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));

        byte[] randomBytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        Instant expiresAt = now.plus(TOKEN_LIFETIME);
        tokens.put(hash(rawToken), new StoredToken(accountId, expiresAt));
        return new IssuedToken(rawToken, TOKEN_LIFETIME.toSeconds());
    }

    /** Consume a token exactly once, so only one concurrent refresh can rotate it. */
    public Optional<UUID> consume(String rawToken) {
        StoredToken token = tokens.remove(hash(rawToken));
        if (token == null || !token.expiresAt().isAfter(clock.instant())) {
            return Optional.empty();
        }
        return Optional.of(token.accountId());
    }

    /** Revocation is idempotent to make logout safe to retry. */
    public void revoke(String rawToken) {
        tokens.remove(hash(rawToken));
    }

    private String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    public record IssuedToken(String value, long expiresIn) {
    }

    private record StoredToken(UUID accountId, Instant expiresAt) {
    }
}
