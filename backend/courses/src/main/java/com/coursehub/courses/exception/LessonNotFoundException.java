package com.coursehub.courses.exception;

public class LessonNotFoundException extends RuntimeException {

    public LessonNotFoundException() {
        super("Lesson not found");
    }

    public LessonNotFoundException(String message) {
        super(message);
    }
}
