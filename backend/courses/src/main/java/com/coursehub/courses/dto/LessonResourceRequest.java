package com.coursehub.courses.dto;

import com.coursehub.courses.model.LessonResource;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LessonResourceRequest(
        @NotNull LessonResource.MediaKind mediaKind,
        @NotNull LessonResource.Provider provider,
        @Size(max = 255) String providerAssetId,
        @Size(max = 255) String providerPublicId,
        @NotBlank @Size(max = 2000) String sourceUrl,
        @NotBlank @Size(max = 255) String fileName,
        @Size(max = 30) String fileFormat,
        @Min(0) Long fileSizeBytes) {

    public LessonResourceRequest {
        providerAssetId = normalizeOptional(providerAssetId);
        providerPublicId = normalizeOptional(providerPublicId);
        sourceUrl = sourceUrl == null ? null : sourceUrl.trim();
        fileName = fileName == null ? null : fileName.trim();
        fileFormat = normalizeOptional(fileFormat);
    }

    private static String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
