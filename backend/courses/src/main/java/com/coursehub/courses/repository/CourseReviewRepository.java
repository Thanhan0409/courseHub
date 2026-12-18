package com.coursehub.courses.repository;

import com.coursehub.courses.model.CourseReview;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseReviewRepository extends JpaRepository<CourseReview, Long> {

    Optional<CourseReview> findTopByCourseIdOrderBySubmittedAtDescIdDesc(Long courseId);

    List<CourseReview> findByCourseIdInOrderBySubmittedAtDescIdDesc(Collection<Long> courseIds);

    void deleteByCourseId(Long courseId);
}