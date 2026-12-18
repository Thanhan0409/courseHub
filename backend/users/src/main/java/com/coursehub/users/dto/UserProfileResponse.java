package com.coursehub.users.dto;

import java.time.Instant;

public record UserProfileResponse(
        String id,
        String email,
        String firstName,
        String lastName,
        String role,
        String status,
        String phone,
        String avatarUrl,
        Instant createdAt) {
}