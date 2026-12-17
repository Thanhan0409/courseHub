package com.coursehub.auth.service;

import com.coursehub.auth.model.AuthRefreshToken;
import com.coursehub.auth.repository.RefreshTokenRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RefreshTokenService {

    private static final Duration TOKEN_LIFETIME = Duration.ofDays(7);
    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenRepository refreshTokenRepository;
    private final SecureRandom secureRandom = new SecureRandom();
    private final Clock clock;

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository, Clock clock) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.clock = clock;
    }

    @Transactional
    public IssuedToken issue(Long userId) {
        Instant now = clock.instant();
        refreshTokenRepository.deleteExpiredByUserId(userId, now);

        byte[] randomBytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        Instant expiresAt = now.plus(TOKEN_LIFETIME);

        refreshTokenRepository.save(new AuthRefreshToken(userId, hash(rawToken), expiresAt, now));
        return new IssuedToken(rawToken, TOKEN_LIFETIME.toSeconds());
    }

    /** Consume a token atomically once, so only one concurrent refresh can rotate it. */
    @Transactional
    public Optional<Long> consume(String rawToken) {
        String tokenHash = hash(rawToken);
        int consumed = refreshTokenRepository.consumeByTokenHash(tokenHash, clock.instant());
        if (consumed != 1) {
            return Optional.empty();
        }
        return refreshTokenRepository.findByTokenHash(tokenHash).map(AuthRefreshToken::getUserId);
    }

    /** Revocation is idempotent to make logout safe to retry. */
    @Transactional
    public void revoke(String rawToken) {
        refreshTokenRepository.revokeByTokenHash(hash(rawToken), clock.instant());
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
}