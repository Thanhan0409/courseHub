package com.coursehub.courses.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ReorderLessonRequest(
        @NotNull Long targetChapterId,
        @NotNull @Min(0) Integer targetIndex) {
}
