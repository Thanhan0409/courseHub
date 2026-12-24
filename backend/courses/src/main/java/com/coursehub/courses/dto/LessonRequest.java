package com.coursehub.courses.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record LessonRequest(
        Long chapterId,
        @NotBlank @Size(max = 200) String lessonName,
        @Size(max = 2000) String description,
        boolean isPreview,
        List<@NotNull @Valid LessonResourceRequest> resources) {

    public LessonRequest {
        lessonName = lessonName == null ? null : lessonName.trim();
        if (description != null) {
            String trimmed = description.trim();
            description = trimmed.isEmpty() ? null : trimmed;
        }
        resources = resources == null ? List.of() : List.copyOf(resources);
    }
}
