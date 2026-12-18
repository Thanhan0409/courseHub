package com.coursehub.users.repository;

import com.coursehub.users.model.TeacherRegistration;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeacherRegistrationRepository extends JpaRepository<TeacherRegistration, Long> {

    List<TeacherRegistration> findByUserIdOrderByCreatedAtDesc(Long userId);
}