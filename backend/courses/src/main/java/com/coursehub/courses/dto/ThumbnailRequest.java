package com.coursehub.courses.dto;

import com.coursehub.courses.model.CourseThumbnail;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ThumbnailRequest(
        @NotNull CourseThumbnail.Provider provider,
        @NotBlank @Size(max = 2000) String sourceUrl,
        @Size(max = 255) String providerAssetId,
        @Size(max = 255) String providerPublicId,
        @Size(max = 30) String fileFormat,
        @Min(0) Long fileSizeBytes) {

    public ThumbnailRequest {
        sourceUrl = sourceUrl == null ? null : sourceUrl.trim();
        providerAssetId = providerAssetId == null ? null : providerAssetId.trim();
        providerPublicId = providerPublicId == null ? null : providerPublicId.trim();
        fileFormat = fileFormat == null ? null : fileFormat.trim();
    }
}