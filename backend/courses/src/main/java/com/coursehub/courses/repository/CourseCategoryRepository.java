package com.coursehub.courses.repository;

import com.coursehub.courses.model.CourseCategory;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseCategoryRepository extends JpaRepository<CourseCategory, Long> {

    List<CourseCategory> findByCourseId(Long courseId);

    List<CourseCategory> findByCourseIdIn(Collection<Long> courseIds);

    void deleteByCourseId(Long courseId);
}