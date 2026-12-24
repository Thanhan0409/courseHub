package com.coursehub.courses.dto;

import jakarta.validation.constraints.NotNull;

public record CloudinaryUploadSignatureRequest(
        @NotNull UploadPurpose purpose) {

    public enum UploadPurpose {
        LESSON_VIDEO,
        LESSON_DOCUMENT,
        COURSE_THUMBNAIL
    }
}
