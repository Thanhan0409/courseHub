package com.coursehub.courses.dto;

import java.time.Instant;

public record CourseReviewResponse(
        Long id,
        String reviewStatus,
        String reviewNote,
        Instant submittedAt,
        Instant reviewedAt) {
}