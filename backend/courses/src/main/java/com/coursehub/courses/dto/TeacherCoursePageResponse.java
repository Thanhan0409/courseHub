package com.coursehub.courses.dto;

import java.util.List;

public record TeacherCoursePageResponse(
        List<CourseResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages,
        TeacherCourseSummaryResponse summary) {
}