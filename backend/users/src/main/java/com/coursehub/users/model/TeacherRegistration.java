package com.coursehub.users.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "TEACHER_REGISTRATION")
public class TeacherRegistration {

    public enum PaymentStatus {
        FREE_WAIVED,
        PENDING_PAYMENT,
        PAID,
        FAILED,
        CANCELED
    }

    public enum Status {
        PENDING_PAYMENT,
        COMPLETED,
        CANCELED,
        REJECTED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "REGISTRATION_ID")
    private Long id;

    @Column(name = "USER_ID", nullable = false)
    private Long userId;

    @Column(name = "EXPERTISE", nullable = false, length = 200)
    private String expertise;

    @Column(name = "MOTIVATION", nullable = false, length = 1000)
    private String motivation;

    @Column(name = "FEE_AMOUNT", nullable = false)
    private long feeAmount;

    @Column(name = "CURRENCY", nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "PAYMENT_STATUS", nullable = false, length = 30)
    private PaymentStatus paymentStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "STATUS", nullable = false, length = 20)
    private Status status;

    @Column(name = "PAYMENT_ORDER_REF", unique = true, length = 100)
    private String paymentOrderRef;

    @Column(name = "CREATED_AT", nullable = false)
    private Instant createdAt;

    @Column(name = "COMPLETED_AT")
    private Instant completedAt;

    protected TeacherRegistration() {
        // Required by JPA
    }

    public static TeacherRegistration completedFree(
            Long userId,
            String expertise,
            String motivation,
            Instant now) {
        var registration = new TeacherRegistration();
        registration.userId = userId;
        registration.expertise = expertise;
        registration.motivation = motivation;
        registration.feeAmount = 0L;
        registration.currency = "VND";
        registration.paymentStatus = PaymentStatus.FREE_WAIVED;
        registration.status = Status.COMPLETED;
        registration.paymentOrderRef = null;
        registration.createdAt = now;
        registration.completedAt = now;
        return registration;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getExpertise() {
        return expertise;
    }

    public String getMotivation() {
        return motivation;
    }

    public long getFeeAmount() {
        return feeAmount;
    }

    public String getCurrency() {
        return currency;
    }

    public PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public Status getStatus() {
        return status;
    }

    public String getPaymentOrderRef() {
        return paymentOrderRef;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }
}