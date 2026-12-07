package com.school.api.repository;

import com.school.api.entity.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

import java.util.List;

@Repository
public interface StudentRepository extends JpaRepository<Student, UUID> {
    List<Student> findBySchoolClass_ClassName(String className);

    java.util.Optional<Student> findByStudentId(String studentId);

    java.util.Optional<Student> findByUser_Id(UUID userId);
}
