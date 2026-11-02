package com.coursehub.auth.model;

import java.util.UUID;

public record Account(UUID id, String email, String firstName, String lastName, String passwordHash) {
}
