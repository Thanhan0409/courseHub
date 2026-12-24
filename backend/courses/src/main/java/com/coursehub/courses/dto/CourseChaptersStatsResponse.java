package com.coursehub.courses.dto;

public record CourseChaptersStatsResponse(
        int chapterCount,
        int lessonCount,
        int videoCount,
        int documentCount,
        int previewCount) {
}
