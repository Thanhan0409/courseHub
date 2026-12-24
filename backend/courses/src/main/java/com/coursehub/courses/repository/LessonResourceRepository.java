package com.coursehub.courses.repository;

import com.coursehub.courses.model.LessonResource;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LessonResourceRepository extends JpaRepository<LessonResource, Long> {

    List<LessonResource> findByLessonIdOrderByIdAsc(Long lessonId);

    List<LessonResource> findByLessonIdInOrderByIdAsc(Collection<Long> lessonIds);

    boolean existsByProviderPublicId(String providerPublicId);

    void deleteByLessonId(Long lessonId);

    void deleteByLessonIdIn(Collection<Long> lessonIds);
}
