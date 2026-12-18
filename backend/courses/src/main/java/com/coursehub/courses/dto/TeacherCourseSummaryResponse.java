package com.coursehub.courses.dto;

public record TeacherCourseSummaryResponse(
        long total,
        long draft,
        long pending,
        long published,
        long rejected,
        long hidden) {
}