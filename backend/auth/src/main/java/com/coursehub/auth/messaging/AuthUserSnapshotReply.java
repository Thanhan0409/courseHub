package com.coursehub.auth.messaging;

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

    public static AuthUserSnapshotReply notFound() {
        return new AuthUserSnapshotReply(false, null, null, null, null, null, null, null);
    }
}
