package com.coursehub.courses.repository;

import com.coursehub.courses.model.Course;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourseRepository extends JpaRepository<Course, Long>, JpaSpecificationExecutor<Course> {

    Optional<Course> findByIdAndTeacherId(Long id, Long teacherId);

    @Query("SELECT c.status AS status, COUNT(c) AS total FROM Course c WHERE c.teacherId = :teacherId GROUP BY c.status")
    List<StatusCount> countByStatusForTeacher(@Param("teacherId") Long teacherId);

    interface StatusCount {
        Course.Status getStatus();
        long getTotal();
    }
}