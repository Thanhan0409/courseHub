package com.coursehub.users.exception;

public class AlreadyTeacherException extends RuntimeException {
    public AlreadyTeacherException() {
        super("Account already has teacher or admin privileges");
    }
}