package com.coursehub.courses.exception;

public class InvalidCourseStateException extends RuntimeException {
    public InvalidCourseStateException(String message) {
        super(message);
    }
}