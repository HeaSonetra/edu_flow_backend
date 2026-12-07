package com.school.api.controller;

import com.school.api.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/students")
@RequiredArgsConstructor
public class StudentDashboardController {

        private final JdbcTemplate jdbcTemplate;

        @GetMapping("/dashboard")
        public ResponseEntity<ApiResponse<Object>> getStudentDashboard() {
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                String identifier = auth != null ? auth.getName() : "";

                // Get student info
                String sql = "SELECT s.id as \"studentId\", s.student_id as \"stuCode\", u.first_name as \"firstName\", u.last_name as \"lastName\", c.name as \"className\", c.id as \"classDbId\" "
                                +
                                "FROM students s " +
                                "JOIN users u ON s.user_id = u.id " +
                                "LEFT JOIN classes c ON s.class_id = c.id " +
                                "WHERE u.email = ? OR u.username = ?";

                List<Map<String, Object>> students = jdbcTemplate.queryForList(sql, identifier, identifier);

                if (students.isEmpty()) {
                        return ResponseEntity.badRequest().body(ApiResponse.error("Student profile not found"));
                }

                Map<String, Object> stuMap = students.get(0);
                String className = (String) stuMap.get("className");
                Object classDbId = stuMap.get("classDbId");

                // Fetch Homework for class
                List<Map<String, Object>> homeworks = new java.util.ArrayList<>();
                if (classDbId != null) {
                        homeworks = jdbcTemplate.queryForList(
                                        "SELECT id, title, description, due_date as \"dueDate\" FROM homeworks WHERE class_id = ? ORDER BY created_at DESC LIMIT 3",
                                        classDbId);
                }

                // Fetch Notices (Deprecated - returns empty list for MVP)
                List<Map<String, Object>> notices = new java.util.ArrayList<>();

                // Fetch Schedule for class
                List<Map<String, Object>> schedules = new java.util.ArrayList<>();
                if (classDbId != null) {
                        schedules = jdbcTemplate.queryForList(
                                        "SELECT css.subject, css.schedule_time as \"time\", u.first_name as \"tFirst\", u.last_name as \"tLast\" "
                                                        +
                                                        "FROM class_schedule_slots css " +
                                                        "LEFT JOIN teachers t ON css.teacher_id = t.id " +
                                                        "LEFT JOIN users u ON t.user_id = u.id " +
                                                        "WHERE css.school_class_id = ? ORDER BY css.schedule_time ASC LIMIT 4",
                                        classDbId);
                }

                Map<String, Object> dashboard = new HashMap<>();
                String fullName = stuMap.get("firstName")
                                + (stuMap.get("lastName") != null ? " " + stuMap.get("lastName") : "");
                dashboard.put("studentName", fullName.trim());
                dashboard.put("studentCode", stuMap.get("stuCode"));
                dashboard.put("className", className != null ? className : "Unassigned");
                dashboard.put("homeworks", homeworks);
                dashboard.put("notices", notices);
                dashboard.put("schedules", schedules);
                // Mocked stats for display
                dashboard.put("attendanceRate", "96%");
                dashboard.put("overallGrade", "A");
                dashboard.put("ranking", "top 10%");

                return ResponseEntity.ok(ApiResponse.success(dashboard, "Fetched student dashboard"));
        }

        @GetMapping("/homework")
        public ResponseEntity<ApiResponse<Object>> getStudentHomework() {
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                String identifier = auth != null ? auth.getName() : "";
                String sql = "SELECT c.id as \"classDbId\" FROM students s JOIN users u ON s.user_id = u.id LEFT JOIN classes c ON s.class_id = c.id WHERE u.email = ? OR u.username = ?";
                List<Map<String, Object>> students = jdbcTemplate.queryForList(sql, identifier, identifier);
                if (students.isEmpty()) {
                        return ResponseEntity.badRequest().body(ApiResponse.error("Student profile not found"));
                }
                Object classDbId = students.get(0).get("classDbId");
                List<Map<String, Object>> homeworks = new java.util.ArrayList<>();
                if (classDbId != null) {
                        homeworks = jdbcTemplate.queryForList(
                                        "SELECT id, title, description, due_date as \"dueDate\" FROM homeworks WHERE class_id = ? ORDER BY created_at DESC",
                                        classDbId);
                }
                return ResponseEntity.ok(ApiResponse.success(homeworks, "Fetched student homeworks"));
        }

        @GetMapping("/notices")
        public ResponseEntity<ApiResponse<Object>> getNotices() {
                // Fetch all notices (Deprecated - returns empty list for MVP)
                List<Map<String, Object>> notices = new java.util.ArrayList<>();
                return ResponseEntity.ok(ApiResponse.success(notices, "Fetched all notices"));
        }

        @GetMapping("/scores")
        public ResponseEntity<ApiResponse<Object>> getStudentScores() {
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                String identifier = auth != null ? auth.getName() : "";

                String sql = "SELECT s.id as \"studentId\", s.class_id as \"classDbId\" FROM students s JOIN users u ON s.user_id = u.id WHERE u.email = ? OR u.username = ?";
                List<Map<String, Object>> students = jdbcTemplate.queryForList(sql, identifier, identifier);
                if (students.isEmpty()) {
                        return ResponseEntity.badRequest().body(ApiResponse.error("Student profile not found"));
                }
                Object studentId = students.get(0).get("studentId");
                Object classDbId = students.get(0).get("classDbId");

                String scoresSql = "SELECT DISTINCT e.exam_code as \"examCode\", e.title as \"examTitle\", sub.name as \"subject\", sub.code as \"subjectCode\", "
                                +
                                "g.attendance_score as \"attendanceScore\", g.homework_score as \"homeworkScore\", " +
                                "g.midterm_score as \"midtermScore\", g.final_score as \"finalScore\" " +
                                "FROM grades class_g " +
                                "JOIN exams e ON class_g.exam_id = e.id " +
                                "JOIN subjects sub ON class_g.subject_id = sub.id " +
                                "LEFT JOIN grades g ON g.exam_id = class_g.exam_id AND g.subject_id = class_g.subject_id AND g.student_id = ? "
                                +
                                "WHERE class_g.class_id = ?";

                List<Map<String, Object>> scores = jdbcTemplate.queryForList(scoresSql, studentId, classDbId);
                return ResponseEntity.ok(ApiResponse.success(scores, "Fetched student scores"));
        }
}
