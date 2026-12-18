package com.coursehub.auth.dto;

public record AccountResponse(String id, String email, String firstName, String lastName, String role) {
}
