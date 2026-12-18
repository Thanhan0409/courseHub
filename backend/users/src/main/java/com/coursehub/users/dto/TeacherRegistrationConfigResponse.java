package com.coursehub.users.dto;

public record TeacherRegistrationConfigResponse(
        long feeAmount,
        String currency,
        boolean paymentRequired,
        String currentRole,
        boolean eligible) {
}