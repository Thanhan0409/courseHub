package com.coursehub.courses.dto;

import java.util.List;

public record CourseChaptersResponse(
        Long courseId,
        CourseChaptersStatsResponse stats,
        List<ChapterResponse> chapters) {
}
