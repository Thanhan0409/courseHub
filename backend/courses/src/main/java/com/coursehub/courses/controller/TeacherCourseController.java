package com.coursehub.courses.controller;

import com.coursehub.courses.dto.CourseRequest;
import com.coursehub.courses.dto.CourseResponse;
import com.coursehub.courses.dto.TeacherCoursePageResponse;
import com.coursehub.courses.model.Course;
import com.coursehub.courses.service.TeacherCourseService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/courses/teacher")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Courses - Teacher", description = "Quản lý khóa học và vòng đời gửi duyệt cho giảng viên")
public class TeacherCourseController {

    private final TeacherCourseService teacherCourseService;

    public TeacherCourseController(TeacherCourseService teacherCourseService) {
        this.teacherCourseService = teacherCourseService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CourseResponse createCourse(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CourseRequest request) {
        return teacherCourseService.createCourse(jwt.getSubject(), request);
    }

    @GetMapping
    public TeacherCoursePageResponse listMyCourses(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Course.Status status,
            @RequestParam(defaultValue = "updated_desc") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return teacherCourseService.listMyCourses(jwt.getSubject(), q, status, sort, page, size);
    }

    @GetMapping("/{courseId}")
    public CourseResponse getMyCourse(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId) {
        return teacherCourseService.getMyCourse(jwt.getSubject(), courseId);
    }

    @PutMapping("/{courseId}")
    public CourseResponse updateCourse(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId,
            @Valid @RequestBody CourseRequest request) {
        return teacherCourseService.updateCourse(jwt.getSubject(), courseId, request);
    }

    @DeleteMapping("/{courseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCourse(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId) {
        teacherCourseService.deleteCourse(jwt.getSubject(), courseId);
    }

    @PostMapping("/{courseId}/submit")
    public CourseResponse submitForReview(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId) {
        return teacherCourseService.submitForReview(jwt.getSubject(), courseId);
    }

    @PostMapping("/{courseId}/hide")
    public CourseResponse hideCourse(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId) {
        return teacherCourseService.hideCourse(jwt.getSubject(), courseId);
    }

    @PostMapping("/{courseId}/unhide")
    public CourseResponse unhideCourse(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId) {
        return teacherCourseService.unhideCourse(jwt.getSubject(), courseId);
    }
}