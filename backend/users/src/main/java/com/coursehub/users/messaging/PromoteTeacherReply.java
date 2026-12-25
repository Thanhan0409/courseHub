package com.coursehub.users.messaging;

public record PromoteTeacherReply(String outcome, String role) {

    public static final String OUTCOME_PROMOTED = "PROMOTED";
    public static final String OUTCOME_ALREADY_TEACHER = "ALREADY_TEACHER";
    public static final String OUTCOME_USER_NOT_FOUND = "USER_NOT_FOUND";
    public static final String OUTCOME_USER_BANNED = "USER_BANNED";
}
