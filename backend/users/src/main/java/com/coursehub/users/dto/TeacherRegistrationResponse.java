package com.coursehub.users.dto;

import java.time.Instant;

public record TeacherRegistrationResponse(
        String registrationId,
        String userId,
        String expertise,
        String motivation,
        long feeAmount,
        String currency,
        String paymentStatus,
        String status,
        boolean paymentRequired,
        String paymentUrl,
        String newRole,
        Instant createdAt,
        Instant completedAt) {
}