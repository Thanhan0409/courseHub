package com.coursehub.courses.dto;

public record CloudinaryUploadSignatureResponse(
        String cloudName,
        String apiKey,
        long timestamp,
        String folder,
        String resourceType,
        String signature,
        String uploadUrl,
        long maxFileSizeBytes) {
}
