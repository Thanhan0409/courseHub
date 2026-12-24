package com.coursehub.courses.controller;

import com.coursehub.courses.dto.CloudinaryUploadSignatureRequest;
import com.coursehub.courses.dto.CloudinaryUploadSignatureResponse;
import com.coursehub.courses.service.CloudinaryMediaService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/courses/teacher/{courseId}/media")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Media - Teacher", description = "Ký chữ ký tải video/tài liệu/ảnh bìa trực tiếp lên Cloudinary")
public class TeacherMediaController {

    private final CloudinaryMediaService cloudinaryMediaService;

    public TeacherMediaController(CloudinaryMediaService cloudinaryMediaService) {
        this.cloudinaryMediaService = cloudinaryMediaService;
    }

    @PostMapping("/upload-signature")
    public CloudinaryUploadSignatureResponse generateUploadSignature(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId,
            @Valid @RequestBody CloudinaryUploadSignatureRequest request) {
        return cloudinaryMediaService.generateUploadSignature(jwt.getSubject(), courseId, request.purpose());
    }
}
