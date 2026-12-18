package com.coursehub.courses.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "COURSE")
public class Course {

    public enum Status {
        DRAFT,
        PENDING,
        PUBLISHED,
        REJECTED,
        HIDDEN
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "COURSE_ID")
    private Long id;

    @Column(name = "COURSE_NAME", nullable = false, length = 200)
    private String courseName;

    @Lob
    @Column(name = "DESCRIPTION")
    private String description;

    @Column(name = "PRICE", nullable = false)
    private long price;

    @Enumerated(EnumType.STRING)
    @Column(name = "STATUS", nullable = false, length = 20)
    private Status status;

    @Column(name = "CREATED_DATE", nullable = false, updatable = false)
    private Instant createdDate;

    @Column(name = "UPDATED_DATE")
    private Instant updatedDate;

    @Column(name = "TEACHER_ID", nullable = false, updatable = false)
    private Long teacherId;

    protected Course() {
    }

    public Course(String courseName, String description, long price, Long teacherId, Instant now) {
        this.courseName = courseName;
        this.description = description;
        this.price = price;
        this.status = Status.DRAFT;
        this.createdDate = now;
        this.updatedDate = now;
        this.teacherId = teacherId;
    }

    public void updateDetails(String courseName, String description, long price, Instant now) {
        this.courseName = courseName;
        this.description = description;
        this.price = price;
        this.updatedDate = now;
    }

    public void changeStatus(Status newStatus, Instant now) {
        this.status = newStatus;
        this.updatedDate = now;
    }

    public Long getId() {
        return id;
    }

    public String getCourseName() {
        return courseName;
    }

    public String getDescription() {
        return description;
    }

    public long getPrice() {
        return price;
    }

    public Status getStatus() {
        return status;
    }

    public Instant getCreatedDate() {
        return createdDate;
    }

    public Instant getUpdatedDate() {
        return updatedDate;
    }

    public Long getTeacherId() {
        return teacherId;
    }
}