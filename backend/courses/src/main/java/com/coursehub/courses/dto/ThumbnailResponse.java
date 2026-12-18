package com.coursehub.courses.dto;

public record ThumbnailResponse(
        String provider,
        String sourceUrl,
        String providerAssetId,
        String providerPublicId,
        String fileFormat,
        Long fileSizeBytes) {
}