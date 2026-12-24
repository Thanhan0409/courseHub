package com.coursehub.courses.repository;

import com.coursehub.courses.model.Chapter;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChapterRepository extends JpaRepository<Chapter, Long> {

    List<Chapter> findByCourseIdOrderByDisplayOrderAscIdAsc(Long courseId);

    Optional<Chapter> findByIdAndCourseId(Long id, Long courseId);

    int countByCourseId(Long courseId);

    void deleteByCourseId(Long courseId);
}
