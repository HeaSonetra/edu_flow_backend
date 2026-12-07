package com.school.api.controller;

import com.school.api.common.ApiResponse;
import com.school.api.entity.User;
import com.school.api.entity.ClassScheduleSlot;
import com.school.api.repository.UserRepository;
import com.school.api.repository.TeacherRepository;
import com.school.api.repository.ClassScheduleSlotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import jakarta.annotation.PostConstruct;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/attendance")
@RequiredArgsConstructor
public class AttendanceController {

    private final JdbcTemplate jdbcTemplate;
    private final UserRepository userRepository;
    private final TeacherRepository teacherRepository;
    private final ClassScheduleSlotRepository classScheduleSlotRepository;

    @PostConstruct
    public void init() {
        jdbcTemplate.execute(
                "CREATE TABLE IF NOT EXISTS attendances (" +
                        "id UUID PRIMARY KEY DEFAULT gen_random_uuid(), " +
                        "student_id UUID NOT NULL, " +
                        "class_id VARCHAR(255) NOT NULL, " +
                        "subject VARCHAR(255) NOT NULL, " +
                        "date VARCHAR(255) NOT NULL, " +
                        "time VARCHAR(255) NOT NULL, " +
                        "status VARCHAR(10) NOT NULL, " +
                        "UNIQUE(student_id, date, subject)" +
                        ")");
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Object>> getAttendanceData(
            @RequestParam(required = false) String classId,
            @RequestParam(required = false) String subject,
            @RequestParam(required = false) String time,
            @RequestParam(required = false) String date) {

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth != null ? auth.getName() : "";
        User currentUser = userRepository.findByEmail(email).orElse(null);

        List<String> availableClasses = new ArrayList<>();
        List<String> availableSubjects = new ArrayList<>();
        List<String> availableTimes = new ArrayList<>();

        if (currentUser != null && currentUser.getRole() == com.school.api.entity.Role.TEACHER) {
            com.school.api.entity.Teacher teacher = teacherRepository.findByUser_Email(email).orElse(null);
            if (teacher != null) {
                // Collect classes from slots
                List<ClassScheduleSlot> slots = classScheduleSlotRepository.findAll().stream()
                        .filter(s -> s.getTeacher() != null && s.getTeacher().getId().equals(teacher.getId())).toList();

                for (ClassScheduleSlot s : slots) {
                    if (s.getSchoolClass() != null) {
                        String cName = s.getSchoolClass().getClassName();
                        if (!availableClasses.contains(cName)) availableClasses.add(cName);
                        if (s.getSubject() != null && !availableSubjects.contains(s.getSubject())) availableSubjects.add(s.getSubject());
                        if (s.getScheduleTime() != null && !availableTimes.contains(s.getScheduleTime())) availableTimes.add(s.getScheduleTime());
                    }
                }

                // Collect from teacher.getAssignments()
                if (teacher.getAssignments() != null) {
                    for (com.school.api.entity.TeacherClassMapping mapping : teacher.getAssignments()) {
                        if (mapping.getSchoolClass() != null) {
                            String cName = mapping.getSchoolClass().getClassName();
                            if (!availableClasses.contains(cName)) availableClasses.add(cName);
                            if (mapping.getSubject() != null && !availableSubjects.contains(mapping.getSubject())) availableSubjects.add(mapping.getSubject());
                            if (mapping.getScheduleTime() != null && !availableTimes.contains(mapping.getScheduleTime())) availableTimes.add(mapping.getScheduleTime());
                        }
                    }
                }
            }
        }

        // If admin or no teacher classes assigned yet, fallback to actual database classes
        if (availableClasses.isEmpty()) {
            availableClasses = jdbcTemplate.queryForList("SELECT name FROM classes", String.class);
        }
        if (availableSubjects.isEmpty()) {
            availableSubjects = jdbcTemplate.queryForList("SELECT name FROM subjects", String.class);
        }
        if (availableSubjects.isEmpty()) {
            availableSubjects = List.of("General");
        }
        if (availableTimes.isEmpty()) {
            availableTimes = List.of("08:00 AM - 09:30 AM", "10:00 AM - 11:30 AM", "01:00 PM - 02:30 PM");
        }

        String selectedClass = (classId != null && !classId.isEmpty()) ? classId : (availableClasses.isEmpty() ? "10A" : availableClasses.get(0));
        String selectedSubject = (subject != null && !subject.isEmpty()) ? subject : (availableSubjects.isEmpty() ? "General" : availableSubjects.get(0));
        String selectedDate = (date != null && !date.isEmpty()) ? date : LocalDate.now().toString();
        String selectedTime = (time != null && !time.isEmpty()) ? time : (availableTimes.isEmpty() ? "08:00 AM - 09:30 AM" : availableTimes.get(0));

        String sql = "SELECT s.id as \"studentId\", u.first_name as \"firstName\", u.last_name as \"lastName\" " +
                "FROM students s " +
                "JOIN users u ON s.user_id = u.id " +
                "JOIN classes c ON s.class_id = c.id " +
                "WHERE c.name = ?";

        List<Map<String, Object>> studentsDb = jdbcTemplate.queryForList(sql, selectedClass);

        List<Map<String, Object>> studentsAtt = studentsDb.stream().map(row -> {
            String stuId = row.get("studentId").toString();
            String name = row.get("firstName") + " " + row.get("lastName");

            List<Map<String, Object>> existing = jdbcTemplate.queryForList(
                    "SELECT status FROM attendances WHERE student_id = ?::uuid AND date = ? AND subject = ?",
                    stuId, selectedDate, selectedSubject);

            String status = existing.isEmpty() ? "" : existing.get(0).get("status").toString();

            Map<String, Object> map = new HashMap<>();
            map.put("id", stuId);
            map.put("name", name);
            map.put("status", status);
            return map;
        }).collect(Collectors.toList());

        Map<String, Object> dashboard = new HashMap<>();
        dashboard.put("classInfo", selectedClass);
        dashboard.put("subject", selectedSubject);
        dashboard.put("date", selectedDate);
        dashboard.put("time", selectedTime);
        dashboard.put("availableClasses", availableClasses);
        dashboard.put("availableSubjects", availableSubjects);
        dashboard.put("availableTimes", availableTimes);
        dashboard.put("students", studentsAtt);

        return ResponseEntity.ok(ApiResponse.success(dashboard, "Fetched attendance for " + selectedClass));
    }

    @PostMapping("/batch")
    @SuppressWarnings("unchecked")
    public ResponseEntity<ApiResponse<Object>> submitAttendance(@RequestBody Map<String, Object> payload) {
        String classId = (String) payload.getOrDefault("classId", "10A");
        String subject = (String) payload.getOrDefault("subject", "Mathematics");
        String date = (String) payload.getOrDefault("date", LocalDate.now().toString());
        String time = (String) payload.getOrDefault("time", "09:00 AM - 10:30 AM");

        List<Map<String, String>> records = (List<Map<String, String>>) payload.get("records");
        if (records == null || records.isEmpty()) {
            return ResponseEntity.ok(ApiResponse.success(null, "No records to save"));
        }

        for (Map<String, String> rec : records) {
            String stuId = rec.get("id");
            String status = rec.get("status");

            jdbcTemplate.update(
                    "INSERT INTO attendances (student_id, class_id, subject, date, time, status) VALUES (?::uuid, ?, ?, ?, ?, ?) "
                            +
                            "ON CONFLICT (student_id, date, subject) DO UPDATE SET status = EXCLUDED.status, time = EXCLUDED.time",
                    stuId, classId, subject, date, time, status);
        }

        return ResponseEntity.ok(ApiResponse.success(null, "Attendance correctly marked"));
    }
}
