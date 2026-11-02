package com.coursehub.auth.dto;

public record CheckEmailResponse(String email, NextStep nextStep) {

    public enum NextStep {
        LOGIN, REGISTER
    }
}
