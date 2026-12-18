package com.coursehub.users.exception;

public class UserNotFoundException extends RuntimeException {
    public UserNotFoundException() {
        super("User account not found");
    }
}