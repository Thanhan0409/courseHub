package com.coursehub.courses.repository;

import com.coursehub.courses.model.CourseThumbnail;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseThumbnailRepository extends JpaRepository<CourseThumbnail, Long> {

    List<CourseThumbnail> findByCourseIdIn(Collection<Long> courseIds);
}