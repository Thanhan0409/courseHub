package com.coursehub.courses.model;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.type.NumericBooleanConverter;

@Entity
@Table(name = "LESSON")
public class Lesson {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "LESSON_ID")
    private Long id;

    @Column(name = "CHAPTER_ID", nullable = false)
    private Long chapterId;

    @Column(name = "LESSON_NAME", nullable = false, length = 200)
    private String lessonName;

    @Column(name = "DISPLAY_ORDER", nullable = false)
    private int displayOrder;

    @Column(name = "DESCRIPTION", length = 2000)
    private String description;

    @Convert(converter = NumericBooleanConverter.class)
    @Column(name = "IS_PREVIEW", nullable = false)
    private boolean preview;

    @Column(name = "CREATED_AT", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "UPDATED_AT", nullable = false)
    private Instant updatedAt;

    protected Lesson() {
    }

    public Lesson(
            Long chapterId,
            String lessonName,
            int displayOrder,
            String description,
            boolean preview,
            Instant now) {
        this.chapterId = chapterId;
        this.lessonName = lessonName;
        this.displayOrder = displayOrder;
        this.description = description;
        this.preview = preview;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void updateDetails(
            Long chapterId,
            String lessonName,
            String description,
            boolean preview,
            Instant now) {
        this.chapterId = chapterId;
        this.lessonName = lessonName;
        this.description = description;
        this.preview = preview;
        this.updatedAt = now;
    }

    public void moveTo(Long chapterId, int displayOrder, Instant now) {
        this.chapterId = chapterId;
        this.displayOrder = displayOrder;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public Long getChapterId() {
        return chapterId;
    }

    public String getLessonName() {
        return lessonName;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public String getDescription() {
        return description;
    }

    public boolean isPreview() {
        return preview;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
