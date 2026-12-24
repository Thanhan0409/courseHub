package com.coursehub.courses.dto;

import java.time.Instant;
import java.util.List;

public record CourseResponse(
        Long id,
        String courseName,
        String description,
        long price,
        String status,
        Long teacherId,
        Instant createdDate,
        Instant updatedDate,
        long lessonCount,
        List<CategoryResponse> categories,
        ThumbnailResponse thumbnail,
        CourseReviewResponse latestReview) {
}