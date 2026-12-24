package com.coursehub.courses.dto;

import java.time.Instant;
import java.util.List;

public record LessonResponse(
        Long id,
        Long chapterId,
        String lessonName,
        int displayOrder,
        String description,
        boolean isPreview,
        List<LessonResourceResponse> resources,
        Instant createdAt,
        Instant updatedAt) {
}
