package com.coursehub.auth.repository;

import com.coursehub.auth.model.AuthRefreshToken;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<AuthRefreshToken, Long> {

    Optional<AuthRefreshToken> findByTokenHash(String tokenHash);

    List<AuthRefreshToken> findByUserId(Long userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE AuthRefreshToken t
            SET t.revokedAt = :now
            WHERE t.tokenHash = :tokenHash
              AND t.revokedAt IS NULL
              AND t.expiresAt > :now
            """)
    int consumeByTokenHash(@Param("tokenHash") String tokenHash, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE AuthRefreshToken t
            SET t.revokedAt = :now
            WHERE t.tokenHash = :tokenHash
              AND t.revokedAt IS NULL
            """)
    int revokeByTokenHash(@Param("tokenHash") String tokenHash, @Param("now") Instant now);

    @Modifying
    @Query("DELETE FROM AuthRefreshToken t WHERE t.userId = :userId AND t.expiresAt <= :now")
    int deleteExpiredByUserId(@Param("userId") Long userId, @Param("now") Instant now);
}