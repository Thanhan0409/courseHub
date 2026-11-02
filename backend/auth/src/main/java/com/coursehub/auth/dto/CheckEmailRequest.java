package com.coursehub.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record CheckEmailRequest(@NotBlank @Email @Size(max = 254) String email) {

    //constructor to normalize email
    public CheckEmailRequest {
        if (email != null) {
            email = email.trim().toLowerCase(Locale.ROOT);
        }
    }
}
