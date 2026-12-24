package com.coursehub.courses.controller;

import com.coursehub.courses.dto.ChapterRequest;
import com.coursehub.courses.dto.ChapterResponse;
import com.coursehub.courses.dto.CourseChaptersResponse;
import com.coursehub.courses.dto.ReorderChaptersRequest;
import com.coursehub.courses.service.TeacherChapterService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/courses/teacher/{courseId}/chapters")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Chapters - Teacher", description = "Quản lý cấu trúc chương học trong khóa học cho giảng viên")
public class TeacherChapterController {

    private final TeacherChapterService teacherChapterService;

    public TeacherChapterController(TeacherChapterService teacherChapterService) {
        this.teacherChapterService = teacherChapterService;
    }

    @GetMapping
    public CourseChaptersResponse getCourseChapters(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId) {
        return teacherChapterService.getCourseChapters(jwt.getSubject(), courseId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ChapterResponse createChapter(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId,
            @Valid @RequestBody ChapterRequest request) {
        return teacherChapterService.createChapter(jwt.getSubject(), courseId, request);
    }

    @PutMapping("/{chapterId}")
    public ChapterResponse updateChapter(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId,
            @PathVariable Long chapterId,
            @Valid @RequestBody ChapterRequest request) {
        return teacherChapterService.updateChapter(jwt.getSubject(), courseId, chapterId, request);
    }

    @DeleteMapping("/{chapterId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteChapter(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId,
            @PathVariable Long chapterId) {
        teacherChapterService.deleteChapter(jwt.getSubject(), courseId, chapterId);
    }

    @PutMapping("/reorder")
    public CourseChaptersResponse reorderChapters(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId,
            @Valid @RequestBody ReorderChaptersRequest request) {
        return teacherChapterService.reorderChapters(jwt.getSubject(), courseId, request);
    }
}
