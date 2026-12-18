package com.coursehub.courses.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CourseRequest(
        @NotBlank @Size(max = 200) String courseName,
        @Size(max = 20000) String description,
        @NotNull @Min(0) Long price,
        @NotEmpty List<@NotNull Long> categoryIds,
        @Valid ThumbnailRequest thumbnail) {

    public CourseRequest {
        courseName = courseName == null ? null : courseName.trim();
        description = description == null ? null : description.trim();
    }
}