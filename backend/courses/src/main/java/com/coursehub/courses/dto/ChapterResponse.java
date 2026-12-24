package com.coursehub.courses.dto;

import java.time.Instant;
import java.util.List;

public record ChapterResponse(
        Long id,
        Long courseId,
        String chapterName,
        int displayOrder,
        List<LessonResponse> lessons,
        Instant createdAt,
        Instant updatedAt) {
}
