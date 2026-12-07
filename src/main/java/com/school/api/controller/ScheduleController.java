package com.school.api.controller;

import com.school.api.common.ApiResponse;
import com.school.api.entity.User;
import com.school.api.entity.SchoolClass;
import com.school.api.repository.UserRepository;
import com.school.api.repository.SchoolClassRepository;
import com.school.api.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import com.school.api.repository.TeacherRepository;
import com.school.api.repository.ClassScheduleSlotRepository;
import com.school.api.entity.ClassScheduleSlot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/schedules")
@RequiredArgsConstructor
public class ScheduleController {

    private final UserRepository userRepository;
    private final SchoolClassRepository schoolClassRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final ClassScheduleSlotRepository classScheduleSlotRepository;

    @GetMapping("/teachers/me")
    public ResponseEntity<ApiResponse<Object>> getDashboardData() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth != null ? auth.getName() : "";
        User currentUser = userRepository.findByEmail(email).orElse(null);

        String teacherTitle = "លោកគ្រូ";
        String teacherGender = "Male";
        List<Map<String, Object>> scheduleList = new ArrayList<>();
        int classesCount = 0;

        if (currentUser != null && currentUser.getRole() == com.school.api.entity.Role.TEACHER) {
            com.school.api.entity.Teacher teacher = teacherRepository.findByUser_Email(email).orElse(null);
            if (teacher != null) {
                if ("Female".equalsIgnoreCase(teacher.getGender())) {
                    teacherTitle = "អ្នកគ្រូ";
                    teacherGender = "Female";
                }
                List<ClassScheduleSlot> slots = classScheduleSlotRepository.findAll().stream()
                        .filter(s -> s.getTeacher() != null && s.getTeacher().getId().equals(teacher.getId())).toList();

                java.util.Set<String> classNames = new java.util.HashSet<>();

                for (ClassScheduleSlot slot : slots) {
                    if (slot.getSchoolClass() != null) {
                        classNames.add(slot.getSchoolClass().getClassName());
                    }
                    Map<String, Object> sMap = new HashMap<>();
                    sMap.put("id", slot.getId() != null ? slot.getId().toString() : java.util.UUID.randomUUID().toString());
                    sMap.put("time", slot.getScheduleTime());
                    sMap.put("dayOfWeek", slot.getDayOfWeek() != null && !slot.getDayOfWeek().isEmpty() ? slot.getDayOfWeek() : "Monday");
                    sMap.put("title", slot.getSchoolClass().getClassName() + " - " + slot.getSubject());
                    sMap.put("room", "Room " + slot.getSchoolClass().getClassName());
                    sMap.put("isActive", false); // Just default to false for now, or true if currently in time window

                    sMap.put("classId", slot.getSchoolClass().getClassName());
                    sMap.put("classUuid", slot.getSchoolClass().getId().toString());
                    sMap.put("className", slot.getSchoolClass().getClassName());
                    sMap.put("subject", slot.getSubject());
                    scheduleList.add(sMap);
                }

                // Also include mappings from teacher.getAssignments()
                if (teacher.getAssignments() != null) {
                    for (com.school.api.entity.TeacherClassMapping mapping : teacher.getAssignments()) {
                        if (mapping.getSchoolClass() != null) {
                            String cName = mapping.getSchoolClass().getClassName();
                            classNames.add(cName);

                            boolean exists = scheduleList.stream().anyMatch(
                                    s -> cName.equals(s.get("className")) &&
                                            mapping.getSubject().equalsIgnoreCase((String) s.get("subject")));
                            if (!exists) {
                                Map<String, Object> sMap = new HashMap<>();
                                sMap.put("id", java.util.UUID.randomUUID().toString());
                                sMap.put("time", mapping.getScheduleTime() != null ? mapping.getScheduleTime()
                                        : "08:00 AM - 09:30 AM");
                                sMap.put("dayOfWeek", mapping.getDayOfWeek() != null && !mapping.getDayOfWeek().isEmpty() ? mapping.getDayOfWeek() : "Monday");
                                sMap.put("title", cName + " - " + mapping.getSubject());
                                sMap.put("room", "Room " + cName);
                                sMap.put("isActive", false);

                                sMap.put("classId", cName);
                                sMap.put("classUuid", mapping.getSchoolClass().getId().toString());
                                sMap.put("className", cName);
                                sMap.put("subject", mapping.getSubject());
                                scheduleList.add(sMap);
                            }
                        }
                    }
                }

                classesCount = classNames.size();
            }
        }

        Map<String, Object> data = new HashMap<>();
        String teacherName = teacherTitle + " " + (currentUser != null ? currentUser.getLastName() : "");
        data.put("teacherName", teacherName);
        data.put("teacherTitle", teacherTitle);
        data.put("gender", teacherGender);
        data.put("classesToday", classesCount);
        data.put("pendingHomework", 0);
        data.put("schedules", scheduleList);

        return ResponseEntity.ok(ApiResponse.success(data, "Dashboard loaded successfully from Database"));
    }

    @GetMapping("/teachers/schedule")
    public ResponseEntity<ApiResponse<Object>> getTeacherSchedule() {
        return getDashboardData();
    }

    @GetMapping("/teachers/classes")
    public ResponseEntity<ApiResponse<Object>> getClasses(@RequestParam(required = false) String search) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth != null ? auth.getName() : "";
        User currentUser = userRepository.findByEmail(email).orElse(null);

        List<Map<String, Object>> responseClasses = new ArrayList<>();

        if (currentUser != null && currentUser.getRole() == com.school.api.entity.Role.TEACHER) {
            com.school.api.entity.Teacher teacher = teacherRepository.findByUser_Email(email).orElse(null);
            if (teacher != null) {
                List<ClassScheduleSlot> slots = classScheduleSlotRepository.findAll().stream()
                        .filter(s -> s.getTeacher() != null && s.getTeacher().getId().equals(teacher.getId())).toList();

                // Group by SchoolClass to prevent returning 3 cards if they teach 3 blocks in 10A
                Map<SchoolClass, List<ClassScheduleSlot>> classToSlots = new HashMap<>();
                for (ClassScheduleSlot slot : slots) {
                    if (slot.getSchoolClass() != null) {
                        classToSlots.computeIfAbsent(slot.getSchoolClass(), k -> new ArrayList<>()).add(slot);
                    }
                }

                // Also include mappings from teacher.getAssignments()
                if (teacher.getAssignments() != null) {
                    for (com.school.api.entity.TeacherClassMapping mapping : teacher.getAssignments()) {
                        if (mapping.getSchoolClass() != null) {
                            classToSlots.computeIfAbsent(mapping.getSchoolClass(), k -> new ArrayList<>());
                        }
                    }
                }

                // Also include classes where this teacher is the Homeroom Teacher (គ្រូបន្ទុកថ្នាក់)
                List<SchoolClass> allDb = schoolClassRepository.findAll();
                for (SchoolClass sc : allDb) {
                    if (sc.getHomeroomTeacher() != null &&
                            (sc.getHomeroomTeacher().getId().equals(currentUser.getId()) || sc.getHomeroomTeacher().getId().equals(teacher.getId()))) {
                        classToSlots.computeIfAbsent(sc, k -> new ArrayList<>());
                    }
                }

                for (Map.Entry<SchoolClass, List<ClassScheduleSlot>> entry : classToSlots.entrySet()) {
                    SchoolClass sc = entry.getKey();
                    List<ClassScheduleSlot> classSlots = entry.getValue();
                    String cName = sc.getClassName();
                    if (search != null && !search.isEmpty() && !cName.toLowerCase().contains(search.toLowerCase())) {
                        continue;
                    }

                    boolean isHomeroom = sc.getHomeroomTeacher() != null &&
                            (sc.getHomeroomTeacher().getId().equals(currentUser.getId()) || sc.getHomeroomTeacher().getId().equals(teacher.getId()));

                    int studentCount = studentRepository.findBySchoolClass_ClassName(cName).size();
                    Map<String, Object> cMap = new HashMap<>();
                    cMap.put("id", cName); // used as primary key in mobile app router
                    cMap.put("uuid", sc.getId().toString());
                    cMap.put("name", cName);
                    cMap.put("isHomeroom", isHomeroom);
                    cMap.put("gradeLevel", sc.getGradeLevel() != null ? sc.getGradeLevel() : 10);

                    if (classSlots.size() > 1) {
                        cMap.put("subject", classSlots.size() + " Schedule Blocks" + (isHomeroom ? " (Homeroom)" : ""));
                        cMap.put("time", "Multiple Times");
                    } else if (classSlots.size() == 1) {
                        cMap.put("subject", classSlots.get(0).getSubject() + (isHomeroom ? " (Homeroom)" : ""));
                        cMap.put("time", classSlots.get(0).getScheduleTime());
                    } else {
                        com.school.api.entity.TeacherClassMapping mapping = teacher.getAssignments() != null ?
                                teacher.getAssignments().stream()
                                        .filter(a -> a.getSchoolClass() != null && a.getSchoolClass().getId().equals(sc.getId()))
                                        .findFirst().orElse(null) : null;
                        cMap.put("subject", mapping != null ? mapping.getSubject() : (isHomeroom ? "គ្រូបន្ទុកថ្នាក់ (Homeroom)" : "General"));
                        cMap.put("time", mapping != null ? mapping.getScheduleTime() : (isHomeroom ? "All Day / Oversight" : "08:00 AM - 09:30 AM"));
                    }

                    cMap.put("students", studentCount);
                    responseClasses.add(cMap);
                }
            }
        } else {
            // ADMIN fallback
            List<SchoolClass> allDbClasses = schoolClassRepository.findAll();
            for (SchoolClass sc : allDbClasses) {
                String cName = sc.getClassName();
                if (search != null && !search.isEmpty() && !cName.toLowerCase().contains(search.toLowerCase())) {
                    continue;
                }
                int studentCount = studentRepository.findBySchoolClass_ClassName(cName).size();
                Map<String, Object> cMap = new HashMap<>();
                cMap.put("id", cName);
                cMap.put("uuid", sc.getId().toString());
                cMap.put("name", cName);
                cMap.put("gradeLevel", sc.getGradeLevel() != null ? sc.getGradeLevel() : 10);
                if (sc.getHomeroomTeacher() != null) {
                    cMap.put("homeroomTeacherId", sc.getHomeroomTeacher().getId().toString());
                    cMap.put("homeroomTeacherName", sc.getHomeroomTeacher().getFirstName() + " " + sc.getHomeroomTeacher().getLastName());
                } else {
                    cMap.put("homeroomTeacherId", null);
                    cMap.put("homeroomTeacherName", "None");
                }
                cMap.put("subject", "View Schedule");
                cMap.put("students", studentCount);
                cMap.put("time", "--");
                responseClasses.add(cMap);
            }
        }

        Map<String, Object> data = new HashMap<>();
        data.put("classes", responseClasses);
        return ResponseEntity.ok(ApiResponse.success(data, "Fetched classes from Database"));
    }
}
