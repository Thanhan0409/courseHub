package com.coursehub.users.messaging;

import java.time.Instant;

public record AuthUserSnapshotReply(
        boolean found,
        Long userId,
        String email,
        String firstName,
        String lastName,
        String role,
        String status,
        Instant createdAt) {
}
