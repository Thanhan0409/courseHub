package com.coursehub.auth.dto;

import java.util.UUID;

public record AccountResponse(UUID id, String email, String firstName, String lastName) {
}
