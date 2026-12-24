package com.coursehub.courses.dto;

public record LessonResourceResponse(
        Long id,
        Long lessonId,
        String mediaKind,
        String provider,
        String providerAssetId,
        String providerPublicId,
        String sourceUrl,
        String fileName,
        String fileFormat,
        Long fileSizeBytes) {
}
