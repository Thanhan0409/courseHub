package com.coursehub.users.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "USER_PROFILE")
public class UserProfile {

    public enum Role {
        STUDENT,
        TEACHER,
        ADMIN
    }

    public enum Status {
        ACTIVE,
        BANNED
    }

    @Id
    @Column(name = "USER_ID")
    private Long id;

    @Column(name = "EMAIL", nullable = false, unique = true, length = 254)
    private String email;

    @Column(name = "FIRST_NAME", nullable = false, length = 100)
    private String firstName;

    @Column(name = "LAST_NAME", nullable = false, length = 100)
    private String lastName;

    @Column(name = "PHONE", length = 20)
    private String phone;

    @Column(name = "AVATAR_URL", length = 2000)
    private String avatarUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "ROLE", nullable = false, length = 20)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(name = "STATUS", nullable = false, length = 20)
    private Status status;

    @Column(name = "CREATED_AT", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "UPDATED_AT")
    private Instant updatedAt;

    protected UserProfile() {
        // Required by JPA
    }

    public UserProfile(
            Long id,
            String email,
            String firstName,
            String lastName,
            Role role,
            Status status,
            Instant createdAt) {
        this.id = id;
        this.email = email;
        this.firstName = firstName;
        this.lastName = lastName;
        this.role = role;
        this.status = status;
        this.createdAt = createdAt;
    }

    public boolean isActive() {
        return status == Status.ACTIVE;
    }

    public boolean isStudent() {
        return role == Role.STUDENT;
    }

    public void promoteToTeacher(Instant now) {
        this.role = Role.TEACHER;
        this.updatedAt = now;
    }

    public void syncFromAuth(
            String email,
            String firstName,
            String lastName,
            Role role,
            Status status,
            Instant now) {
        this.email = email;
        this.firstName = firstName;
        this.lastName = lastName;
        this.role = role;
        this.status = status;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getPhone() {
        return phone;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public Role getRole() {
        return role;
    }

    public Status getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
