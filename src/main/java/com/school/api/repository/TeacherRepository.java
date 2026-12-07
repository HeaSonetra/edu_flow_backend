package com.school.api.repository;

import com.school.api.entity.Teacher;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface TeacherRepository extends JpaRepository<Teacher, UUID> {
    Optional<Teacher> findByUser_Email(String email);

    Optional<Teacher> findByUser_Id(UUID userId);

    Optional<Teacher> findByEmployeeId(String employeeId);
}
