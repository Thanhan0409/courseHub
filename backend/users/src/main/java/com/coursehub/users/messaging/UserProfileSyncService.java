package com.coursehub.users.messaging;

import com.coursehub.users.model.UserProfile;
import com.coursehub.users.repository.UserProfileRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserProfileSyncService {

    private final UserProfileRepository userProfileRepository;
    private final Clock clock;

    public UserProfileSyncService(UserProfileRepository userProfileRepository, Clock clock) {
        this.userProfileRepository = userProfileRepository;
        this.clock = clock;
    }

    @Transactional
    public UserProfile upsertProfile(
            Long userId,
            String email,
            String firstName,
            String lastName,
            String role,
            String status,
            Instant createdAt) {
        UserProfile.Role parsedRole = parseRole(role);
        UserProfile.Status parsedStatus = parseStatus(status);
        Instant now = clock.instant();
        Instant effectiveCreatedAt = createdAt != null ? createdAt : now;

        return userProfileRepository.findById(userId)
                .map(existing -> {
                    existing.syncFromAuth(email, firstName, lastName, parsedRole, parsedStatus, now);
                    return userProfileRepository.saveAndFlush(existing);
                })
                .orElseGet(() -> {
                    var profile = new UserProfile(
                            userId,
                            email,
                            firstName,
                            lastName,
                            parsedRole,
                            parsedStatus,
                            effectiveCreatedAt);
                    try {
                        return userProfileRepository.saveAndFlush(profile);
                    } catch (DataIntegrityViolationException exception) {
                        // Concurrent event/RPC delivery may have inserted the same userId first.
                        return userProfileRepository.findById(userId)
                                .orElseThrow(() -> exception);
                    }
                });
    }

    private UserProfile.Role parseRole(String raw) {
        if (raw == null || raw.isBlank()) {
            return UserProfile.Role.STUDENT;
        }
        return UserProfile.Role.valueOf(raw.trim().toUpperCase());
    }

    private UserProfile.Status parseStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return UserProfile.Status.ACTIVE;
        }
        return UserProfile.Status.valueOf(raw.trim().toUpperCase());
    }
}
