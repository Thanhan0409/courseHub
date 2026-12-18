package com.coursehub.courses.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "COURSE_CATEGORY")
public class CourseCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "COURSE_CATEGORY_ID")
    private Long id;

    @Column(name = "COURSE_ID", nullable = false)
    private Long courseId;

    @Column(name = "CATEGORY_ID", nullable = false)
    private Long categoryId;

    protected CourseCategory() {
    }

    public CourseCategory(Long courseId, Long categoryId) {
        this.courseId = courseId;
        this.categoryId = categoryId;
    }

    public Long getId() {
        return id;
    }

    public Long getCourseId() {
        return courseId;
    }

    public Long getCategoryId() {
        return categoryId;
    }
}