package com.school.api.repository;

import com.school.api.entity.ClassScheduleSlot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ClassScheduleSlotRepository extends JpaRepository<ClassScheduleSlot, UUID> {
    List<ClassScheduleSlot> findBySchoolClass_Id(UUID classId);

    List<ClassScheduleSlot> findBySchoolClass_ClassName(String className);
}
