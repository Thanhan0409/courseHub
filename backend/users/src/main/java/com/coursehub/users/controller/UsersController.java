package com.coursehub.users.controller;

import com.coursehub.users.dto.TeacherRegistrationConfigResponse;
import com.coursehub.users.dto.TeacherRegistrationRequest;
import com.coursehub.users.dto.TeacherRegistrationResponse;
import com.coursehub.users.dto.UserProfileResponse;
import com.coursehub.users.service.TeacherRegistrationService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Users", description = "Hồ sơ người dùng và đăng ký trở thành giảng viên")
public class UsersController {

    private final TeacherRegistrationService teacherRegistrationService;

    public UsersController(TeacherRegistrationService teacherRegistrationService) {
        this.teacherRegistrationService = teacherRegistrationService;
    }

    @GetMapping("/me")
    public UserProfileResponse me(@AuthenticationPrincipal Jwt jwt) {
        return teacherRegistrationService.getProfile(jwt.getSubject());
    }

    @GetMapping("/me/teacher-registration/config")
    public TeacherRegistrationConfigResponse registrationConfig(@AuthenticationPrincipal Jwt jwt) {
        return teacherRegistrationService.getConfig(jwt.getSubject());
    }

    @GetMapping("/me/teacher-registration")
    public List<TeacherRegistrationResponse> myRegistrations(@AuthenticationPrincipal Jwt jwt) {
        return teacherRegistrationService.getMyRegistrations(jwt.getSubject());
    }

    @PostMapping("/me/teacher-registration")
    @ResponseStatus(HttpStatus.CREATED)
    public TeacherRegistrationResponse registerAsTeacher(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody TeacherRegistrationRequest request) {
        return teacherRegistrationService.registerAsTeacher(jwt.getSubject(), request);
    }
}