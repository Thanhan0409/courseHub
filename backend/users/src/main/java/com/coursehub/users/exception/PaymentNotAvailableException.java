package com.coursehub.users.exception;

public class PaymentNotAvailableException extends RuntimeException {
    public PaymentNotAvailableException() {
        super("Paid teacher registration requires Payment Service, which is not yet configured");
    }
}