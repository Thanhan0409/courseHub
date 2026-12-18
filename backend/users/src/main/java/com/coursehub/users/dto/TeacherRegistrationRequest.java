package com.coursehub.users.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TeacherRegistrationRequest(
        @NotBlank @Size(max = 200) String expertise,
        @NotBlank @Size(max = 1000) String motivation) {

    public TeacherRegistrationRequest {
        expertise = expertise == null ? null : expertise.trim();
        motivation = motivation == null ? null : motivation.trim();
    }
}