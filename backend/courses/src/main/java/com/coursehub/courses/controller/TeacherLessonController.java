package com.coursehub.courses.controller;

import com.coursehub.courses.dto.LessonRequest;
import com.coursehub.courses.dto.LessonResponse;
import com.coursehub.courses.dto.ReorderLessonRequest;
import com.coursehub.courses.service.TeacherLessonService;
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
@RequestMapping("/api/courses/teacher/{courseId}")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Lessons - Teacher", description = "Quản lý bài học và tài nguyên bài giảng cho giảng viên")
public class TeacherLessonController {

    private final TeacherLessonService teacherLessonService;

    public TeacherLessonController(TeacherLessonService teacherLessonService) {
        this.teacherLessonService = teacherLessonService;
    }

    @GetMapping("/lessons/{lessonId}")
    public LessonResponse getLesson(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId,
            @PathVariable Long lessonId) {
        return teacherLessonService.getLesson(jwt.getSubject(), courseId, lessonId);
    }

    @PostMapping("/chapters/{chapterId}/lessons")
    @ResponseStatus(HttpStatus.CREATED)
    public LessonResponse createLesson(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId,
            @PathVariable Long chapterId,
            @Valid @RequestBody LessonRequest request) {
        return teacherLessonService.createLesson(jwt.getSubject(), courseId, chapterId, request);
    }

    @PutMapping("/lessons/{lessonId}")
    public LessonResponse updateLesson(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId,
            @PathVariable Long lessonId,
            @Valid @RequestBody LessonRequest request) {
        return teacherLessonService.updateLesson(jwt.getSubject(), courseId, lessonId, request);
    }

    @PostMapping("/lessons/{lessonId}/duplicate")
    @ResponseStatus(HttpStatus.CREATED)
    public LessonResponse duplicateLesson(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId,
            @PathVariable Long lessonId) {
        return teacherLessonService.duplicateLesson(jwt.getSubject(), courseId, lessonId);
    }

    @DeleteMapping("/lessons/{lessonId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLesson(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId,
            @PathVariable Long lessonId) {
        teacherLessonService.deleteLesson(jwt.getSubject(), courseId, lessonId);
    }

    @PutMapping("/lessons/{lessonId}/reorder")
    public LessonResponse reorderLesson(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId,
            @PathVariable Long lessonId,
            @Valid @RequestBody ReorderLessonRequest request) {
        return teacherLessonService.reorderLesson(jwt.getSubject(), courseId, lessonId, request);
    }
}
