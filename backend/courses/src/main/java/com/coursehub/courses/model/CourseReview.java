package com.coursehub.courses.model;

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
@Table(name = "COURSE_REVIEW")
public class CourseReview {

    public enum ReviewStatus {
        PENDING,
        APPROVED,
        REJECTED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "COURSE_REVIEW_ID")
    private Long id;

    @Column(name = "COURSE_ID", nullable = false)
    private Long courseId;

    @Column(name = "SUBMITTED_BY", nullable = false)
    private Long submittedBy;

    @Column(name = "REVIEWED_BY")
    private Long reviewedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "REVIEW_STATUS", nullable = false, length = 20)
    private ReviewStatus reviewStatus;

    @Column(name = "SUBMITTED_AT", nullable = false)
    private Instant submittedAt;

    @Column(name = "REVIEWED_AT")
    private Instant reviewedAt;

    @Column(name = "REVIEW_NOTE", length = 1000)
    private String reviewNote;

    protected CourseReview() {
    }

    public static CourseReview submitted(Long courseId, Long submittedBy, Instant now) {
        var review = new CourseReview();
        review.courseId = courseId;
        review.submittedBy = submittedBy;
        review.reviewStatus = ReviewStatus.PENDING;
        review.submittedAt = now;
        return review;
    }

    public Long getId() {
        return id;
    }

    public Long getCourseId() {
        return courseId;
    }

    public Long getSubmittedBy() {
        return submittedBy;
    }

    public Long getReviewedBy() {
        return reviewedBy;
    }

    public ReviewStatus getReviewStatus() {
        return reviewStatus;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public String getReviewNote() {
        return reviewNote;
    }
}