package com.coursehub.courses.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChapterRequest(
        @NotBlank @Size(max = 200) String chapterName) {

    public ChapterRequest {
        chapterName = chapterName == null ? null : chapterName.trim();
    }
}
