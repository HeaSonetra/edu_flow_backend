package com.school.api.controller;

import com.school.api.common.ApiResponse;
import com.school.api.entity.Role;
import com.school.api.entity.User;
import com.school.api.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/grades")
@RequiredArgsConstructor
public class GradeController {

    private final JdbcTemplate jdbcTemplate;
    private final UserRepository userRepository;

    @GetMapping
    public ResponseEntity<ApiResponse<Object>> getGrades(
            @RequestParam(required = false) String classId,
            @RequestParam(required = false) String examEventId,
            @RequestParam(required = false) String subjectId) {

        StringBuilder sqlBuilder = new StringBuilder(
                "SELECT s.id as \"studentId\", s.student_id as \"studentCode\", u.first_name as \"firstName\", u.last_name as \"lastName\", sub.name as \"subject\", sub.code as \"subjectCode\", g.attendance_score as \"attendanceScore\", "
                        +
                        "g.homework_score as \"homeworkScore\", g.midterm_score as \"midtermScore\", " +
                        "g.final_score as \"finalScore\" " +
                        "FROM grades g " +
                        "JOIN students s ON g.student_id = s.id " +
                        "JOIN users u ON s.user_id = u.id " +
                        "JOIN exams e ON g.exam_id = e.id " +
                        "JOIN classes c ON g.class_id = c.id " +
                        "JOIN subjects sub ON g.subject_id = sub.id " +
                        "WHERE c.name = ? AND e.exam_code = ?");

        java.util.List<Object> params = new java.util.ArrayList<>();
        params.add(classId);
        params.add(examEventId);

        if (subjectId != null && !subjectId.isEmpty() && !subjectId.equals("null")) {
            sqlBuilder.append(" AND (sub.code = ? OR sub.name = ?)");
            params.add(subjectId);
            params.add(subjectId);
        }

        List<Map<String, Object>> grades = jdbcTemplate.queryForList(sqlBuilder.toString(), params.toArray());

        return ResponseEntity.ok(ApiResponse.success(grades, "Fetched grades from PostgreSQL"));
    }

    @PostMapping("/batch")
    public ResponseEntity<ApiResponse<Object>> submitGradesBatch(@RequestBody Map<String, Object> payload) {
        String examEventId = (String) payload.get("examEventId");
        String className = (String) payload.get("classId");
        String subjectCode = (String) payload.get("subjectId");

        // 0. Security Verification: Homeroom Teacher vs Subject Teacher
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth != null ? auth.getName() : "";
        User currentUser = userRepository.findByEmail(email).orElse(null);

        if (currentUser != null && currentUser.getRole() == Role.TEACHER) {
            // Check if current user is the Homeroom Teacher (គ្រូបន្ទុកថ្នាក់)
            Integer hrCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM classes c "
                            + "LEFT JOIN teachers t ON t.user_id = ? "
                            + "WHERE (c.name = ? OR c.id::text = ?) "
                            + "AND (c.homeroom_teacher_id = ? OR c.homeroom_teacher_id = t.id)",
                    Integer.class, currentUser.getId(), className, className, currentUser.getId());
            boolean isHomeroom = hrCount != null && hrCount > 0;

            if (!isHomeroom) {
                // If not homeroom teacher, verify this teacher is assigned to this subject in class_schedule_slots or teacher_classes
                Integer slotCount = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM class_schedule_slots css "
                                + "JOIN classes c ON css.school_class_id = c.id "
                                + "JOIN teachers t ON css.teacher_id = t.id "
                                + "WHERE (c.name = ? OR c.id::text = ?) AND t.user_id = ? "
                                + "AND (LOWER(css.subject) = LOWER(?) OR LOWER(css.subject) IN (SELECT LOWER(name) FROM subjects WHERE code = ? OR name = ?))",
                        Integer.class, className, className, currentUser.getId(), subjectCode, subjectCode, subjectCode);

                Integer tcCount = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM teacher_classes tc "
                                + "JOIN classes c ON tc.class_id = c.id "
                                + "JOIN teachers t ON tc.teacher_id = t.id "
                                + "WHERE (c.name = ? OR c.id::text = ?) AND t.user_id = ? "
                                + "AND (LOWER(tc.subject) = LOWER(?) OR LOWER(tc.subject) IN (SELECT LOWER(name) FROM subjects WHERE code = ? OR name = ?))",
                        Integer.class, className, className, currentUser.getId(), subjectCode, subjectCode, subjectCode);

                boolean isAssignedSubject = (slotCount != null && slotCount > 0) || (tcCount != null && tcCount > 0);

                if (!isAssignedSubject) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(
                            "អ្នកមិនមានសិទ្ធិបញ្ចូលពិន្ទុមុខវិជ្ជានេះទេ ព្រោះលោកអ្នកមិនមែនជាគ្រូបន្ទុកថ្នាក់ ឬជាគ្រូបង្រៀនមុខវិជ្ជានេះឡើយ (Permission denied: only homeroom teachers can grade all subjects; subject teachers can only grade their assigned subject)."));
                }
            }
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> grades = (List<Map<String, Object>>) payload.get("grades");
        if (grades == null || grades.isEmpty()) {
            return ResponseEntity.ok(ApiResponse.success(null, "No grades sent"));
        }

        // 1. Ensure Exam exists
        List<Map<String, Object>> exams = jdbcTemplate.queryForList("SELECT id FROM exams WHERE exam_code = ? OR id::text = ?",
                examEventId, examEventId);
        UUID examId;
        if (exams.isEmpty()) {
            examId = UUID.randomUUID();
            jdbcTemplate.update("INSERT INTO exams (id, title, exam_type, exam_code) VALUES (?, ?, ?, ?)", examId,
                    "Generated " + examEventId, "MONTHLY", examEventId);
        } else {
            examId = (UUID) exams.get(0).get("id");
        }

        // 2. Ensure Subject exists
        List<Map<String, Object>> subjects = jdbcTemplate.queryForList("SELECT id FROM subjects WHERE code = ? OR name = ?",
                subjectCode, subjectCode);
        UUID subjId;
        if (subjects.isEmpty()) {
            subjId = UUID.randomUUID();
            jdbcTemplate.update("INSERT INTO subjects (id, name, code) VALUES (?, ?, ?)", subjId,
                    subjectCode, subjectCode);
        } else {
            subjId = (UUID) subjects.get(0).get("id");
        }

        // 3. Get Class UUID
        List<Map<String, Object>> classes = jdbcTemplate.queryForList("SELECT id FROM classes WHERE name = ? OR id::text = ?",
                className, className);
        if (classes.isEmpty()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Class " + className + " not found in Postgres"));
        }
        UUID classDbId = (UUID) classes.get(0).get("id");

        // 4. Upsert Grades
        for (Map<String, Object> g : grades) {
            String studentUidStr = (String) g.get("studentId");
            UUID sId;
            try {
                sId = UUID.fromString(studentUidStr);
            } catch (Exception ex) {
                continue;
            }

            // Get student UUID confirmation
            List<Map<String, Object>> stus = jdbcTemplate.queryForList("SELECT id FROM students WHERE id = ?", sId);
            if (stus.isEmpty())
                continue;

            double att = parseDouble(g.get("attendanceScore"));
            double hw = parseDouble(g.get("homeworkScore"));
            double mid = parseDouble(g.get("midtermScore"));
            double fin = parseDouble(g.get("finalScore"));

            String upsert = "INSERT INTO grades (exam_id, student_id, subject_id, class_id, attendance_score, homework_score, midterm_score, final_score) "
                    +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?) " +
                    "ON CONFLICT (exam_id, student_id, subject_id) DO UPDATE SET " +
                    "attendance_score = EXCLUDED.attendance_score, " +
                    "homework_score = EXCLUDED.homework_score, " +
                    "midterm_score = EXCLUDED.midterm_score, " +
                    "final_score = EXCLUDED.final_score";

            jdbcTemplate.update(upsert, examId, sId, subjId, classDbId, att, hw, mid, fin);
        }

        return ResponseEntity.ok(ApiResponse.success(null, "Grades successfully saved in PostgreSQL"));
    }

    private double parseDouble(Object val) {
        if (val == null)
            return 0.0;
        if (val instanceof Number)
            return ((Number) val).doubleValue();
        try {
            return Double.parseDouble(val.toString());
        } catch (Exception e) {
            return 0.0;
        }
    }
}

