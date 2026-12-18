package com.coursehub.users.exception;

public class UserBannedException extends RuntimeException {
    public UserBannedException() {
        super("Account is banned");
    }
}