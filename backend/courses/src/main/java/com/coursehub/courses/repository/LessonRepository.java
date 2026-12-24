package com.coursehub.courses.repository;

import com.coursehub.courses.model.Lesson;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LessonRepository extends JpaRepository<Lesson, Long> {

    interface CourseLessonCount {
        Long getCourseId();

        long getTotal();
    }

    List<Lesson> findByChapterIdOrderByDisplayOrderAscIdAsc(Long chapterId);

    List<Lesson> findByChapterIdInOrderByDisplayOrderAscIdAsc(Collection<Long> chapterIds);

    int countByChapterId(Long chapterId);

    @Query("""
            SELECT COUNT(l)
            FROM Lesson l
            WHERE l.chapterId IN (SELECT c.id FROM Chapter c WHERE c.courseId = :courseId)
            """)
    long countByCourseId(@Param("courseId") Long courseId);

    @Query("""
            SELECT c.courseId AS courseId, COUNT(l.id) AS total
            FROM Lesson l JOIN Chapter c ON l.chapterId = c.id
            WHERE c.courseId IN :courseIds
            GROUP BY c.courseId
            """)
    List<CourseLessonCount> countByCourseIdIn(@Param("courseIds") Collection<Long> courseIds);

    void deleteByChapterId(Long chapterId);

    void deleteByChapterIdIn(Collection<Long> chapterIds);
}
