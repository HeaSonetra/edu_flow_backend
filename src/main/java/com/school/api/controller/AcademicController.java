package com.school.api.controller;

import com.school.api.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/academic")
@RequiredArgsConstructor
public class AcademicController {

    private final JdbcTemplate jdbcTemplate;

    @GetMapping("/exams")
    public ResponseEntity<ApiResponse<Object>> getExams(
            @RequestParam(required = false) String classId,
            @RequestParam(required = false) Integer gradeLevel) {

        Integer targetGrade = gradeLevel;
        if (targetGrade == null && classId != null && !classId.trim().isEmpty()) {
            List<Map<String, Object>> classRows = jdbcTemplate.queryForList(
                    "SELECT grade_level FROM classes WHERE name = ? OR id::text = ?", classId, classId);
            if (!classRows.isEmpty() && classRows.get(0).get("grade_level") != null) {
                targetGrade = ((Number) classRows.get(0).get("grade_level")).intValue();
            }
        }

        String sql = "SELECT id, exam_code, title, exam_type, grade_level, academic_month, subjects, description, created_at "
                + "FROM exams WHERE exam_code IS NOT NULL ";
        List<Object> params = new ArrayList<>();

        if (targetGrade != null && targetGrade > 0) {
            sql += "AND (grade_level IS NULL OR grade_level = 0 OR grade_level = ?) ";
            params.add(targetGrade);
        }

        sql += "ORDER BY created_at DESC";

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, params.toArray());
        List<Map<String, Object>> responseList = new ArrayList<>();

        for (Map<String, Object> r : rows) {
            Map<String, Object> map = new HashMap<>();
            String code = (String) r.get("exam_code");
            map.put("id", code); // logical ID for grading compatibility
            map.put("uuid", r.get("id") != null ? r.get("id").toString() : "");
            map.put("examCode", code);
            map.put("title", r.get("title"));
            map.put("examType", r.get("exam_type"));
            map.put("gradeLevel", r.get("grade_level"));
            map.put("academicMonth", r.get("academic_month"));
            map.put("subjects", r.get("subjects"));
            map.put("description", r.get("description"));
            responseList.add(map);
        }

        return ResponseEntity.ok(ApiResponse.success(responseList, "Fetched exams"));
    }

    @PostMapping("/exams")
    public ResponseEntity<ApiResponse<Object>> createExam(@RequestBody Map<String, Object> payload) {
        String examCode = (String) payload.get("examCode");
        String title = (String) payload.get("title");
        String examType = (String) payload.getOrDefault("examType", "MONTHLY");
        String academicMonth = (String) payload.get("academicMonth");
        String description = (String) payload.get("description");
        String subjects = (String) payload.get("subjects");

        Integer gradeLevel = null;
        if (payload.get("gradeLevel") != null) {
            try {
                gradeLevel = Integer.parseInt(payload.get("gradeLevel").toString());
            } catch (Exception ignored) {}
        }

        if (examCode == null || examCode.trim().isEmpty()) {
            examCode = "EXAM-" + (gradeLevel != null ? "G" + gradeLevel + "-" : "") + System.currentTimeMillis();
        }

        // Check if exam_code already exists
        List<Map<String, Object>> existing = jdbcTemplate.queryForList("SELECT id FROM exams WHERE exam_code = ?", examCode);
        if (!existing.isEmpty()) {
            examCode = examCode + "-" + (System.currentTimeMillis() % 1000);
        }

        jdbcTemplate.update(
                "INSERT INTO exams (id, exam_code, title, exam_type, grade_level, academic_month, subjects, description) "
                        + "VALUES (gen_random_uuid(), ?, ?, ?, ?, ?, ?, ?)",
                examCode, title, examType, gradeLevel, academicMonth, subjects, description);

        Map<String, Object> result = new HashMap<>();
        result.put("examCode", examCode);
        result.put("title", title);
        result.put("gradeLevel", gradeLevel);
        result.put("academicMonth", academicMonth);
        result.put("subjects", subjects);

        return ResponseEntity.ok(ApiResponse.success(result, "High School Exam scheduled successfully"));
    }

    @GetMapping("/subjects")
    public ResponseEntity<ApiResponse<Object>> getSubjects(
            @RequestParam(required = false) String classId,
            @RequestParam(required = false) String examId) {
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        String email = auth != null ? auth.getName() : "";
        List<Map<String, Object>> subjects = new ArrayList<>();
        boolean isHomeroom = false;

        // 1. Fetch subjects configured for this exam if examId is provided
        List<String> examSubjectFilter = new ArrayList<>();
        if (examId != null && !examId.trim().isEmpty()) {
            List<Map<String, Object>> exRows = jdbcTemplate.queryForList(
                    "SELECT subjects FROM exams WHERE exam_code = ? OR id::text = ?", examId, examId);
            if (!exRows.isEmpty() && exRows.get(0).get("subjects") != null) {
                String subStr = (String) exRows.get(0).get("subjects");
                for (String s : subStr.split(",")) {
                    if (!s.trim().isEmpty()) {
                        examSubjectFilter.add(s.trim());
                    }
                }
            }
        }

        if (!email.isEmpty()) {
            List<Map<String, Object>> userRows = jdbcTemplate.queryForList("SELECT id, role FROM users WHERE email = ?",
                    email);
            if (!userRows.isEmpty()) {
                String role = (String) userRows.get(0).get("role");
                UUID userId = (UUID) userRows.get(0).get("id");

                if ("ADMIN".equals(role) || "SUPER_ADMIN".equals(role)) {
                    isHomeroom = true; // Admin has full homeroom-level access across all subjects
                    subjects = getAllStandardSubjects();
                } else if ("TEACHER".equals(role)) {
                    // Check if teacher is Homeroom Teacher (គ្រូបន្ទុកថ្នាក់) for this specific class!
                    if (classId != null && !classId.trim().isEmpty()) {
                        List<Map<String, Object>> hrCheck = jdbcTemplate.queryForList(
                                "SELECT c.id FROM classes c "
                                        + "LEFT JOIN teachers t ON t.user_id = ? "
                                        + "WHERE (c.name = ? OR c.id::text = ?) "
                                        + "AND (c.homeroom_teacher_id = ? OR c.homeroom_teacher_id = t.id)",
                                userId, classId, classId, userId);
                        isHomeroom = !hrCheck.isEmpty();
                    }

                    if (isHomeroom) {
                        // គ្រូបន្ទុកថ្នាក់: Can view & grade ALL subjects of this class!
                        subjects = getAllStandardSubjects();
                    } else if (classId != null && !classId.trim().isEmpty()) {
                        // គ្រូទទួលខុសត្រូវតាមមុខវិជ្ជា: ONLY sees their own assigned subject(s) for this class!
                        subjects = jdbcTemplate.queryForList(
                                "SELECT DISTINCT css.subject AS id, css.subject AS name FROM class_schedule_slots css "
                                        + "JOIN teachers t ON css.teacher_id = t.id "
                                        + "JOIN classes c ON css.school_class_id = c.id "
                                        + "WHERE t.user_id = ? AND (c.name = ? OR c.id::text = ?) "
                                        + "UNION "
                                        + "SELECT DISTINCT tc.subject AS id, tc.subject AS name FROM teacher_classes tc "
                                        + "JOIN teachers t ON tc.teacher_id = t.id "
                                        + "JOIN classes c ON tc.class_id = c.id "
                                        + "WHERE t.user_id = ? AND (c.name = ? OR c.id::text = ?)",
                                userId, classId, classId, userId, classId, classId);
                    } else {
                        // Fallback across all classes for this teacher
                        subjects = jdbcTemplate.queryForList(
                                "SELECT DISTINCT css.subject AS id, css.subject AS name FROM class_schedule_slots css "
                                        + "JOIN teachers t ON css.teacher_id = t.id WHERE t.user_id = ? "
                                        + "UNION "
                                        + "SELECT DISTINCT tc.subject AS id, tc.subject AS name FROM teacher_classes tc "
                                        + "JOIN teachers t ON tc.teacher_id = t.id WHERE t.user_id = ?",
                                userId, userId);
                    }
                } else {
                    subjects = getAllStandardSubjects();
                }
            } else {
                subjects = getAllStandardSubjects();
            }
        } else {
            subjects = getAllStandardSubjects();
        }

        // If exam defines specific subjects, and teacher is homeroom / admin, filter to only exam's subjects
        if (!examSubjectFilter.isEmpty()) {
            if (isHomeroom || !email.isEmpty() && subjects.size() > examSubjectFilter.size()) {
                List<Map<String, Object>> filtered = new ArrayList<>();
                for (Map<String, Object> s : subjects) {
                    String sName = (String) s.get("name");
                    String sId = (String) s.get("id");
                    if (examSubjectFilter.contains(sName) || examSubjectFilter.contains(sId)) {
                        filtered.add(s);
                    }
                }
                if (!filtered.isEmpty()) {
                    subjects = filtered;
                }
            }
        }

        if (subjects.isEmpty()) {
            subjects = getAllStandardSubjects();
        }

        // For clean compatibility, return map with both subjects list and homeroom status
        Map<String, Object> responseData = new HashMap<>();
        responseData.put("subjects", subjects);
        responseData.put("isHomeroom", isHomeroom);
        responseData.put("teacherRole", isHomeroom ? "HOMEROOM_TEACHER" : "SUBJECT_TEACHER");

        return ResponseEntity.ok(ApiResponse.success(responseData, "Fetched subjects"));
    }

    private List<Map<String, Object>> getAllStandardSubjects() {
        List<Map<String, Object>> list = jdbcTemplate.queryForList(
                "SELECT COALESCE(NULLIF(name, ''), code) AS id, name FROM subjects ORDER BY name ASC");
        if (list.isEmpty()) {
            list = List.of(
                    Map.of("id", "ភាសាខ្មែរ (Khmer)", "name", "ភាសាខ្មែរ (Khmer)"),
                    Map.of("id", "គណិតវិទ្យា (Mathematics)", "name", "គណិតវិទ្យា (Mathematics)"),
                    Map.of("id", "រូបវិទ្យា (Physics)", "name", "រូបវិទ្យា (Physics)"),
                    Map.of("id", "គីមីវិទ្យា (Chemistry)", "name", "គីមីវិទ្យា (Chemistry)"),
                    Map.of("id", "ជីវវិទ្យា (Biology)", "name", "ជីវវិទ្យា (Biology)"),
                    Map.of("id", "ប្រវត្តិវិទ្យា (History)", "name", "ប្រវត្តិវិទ្យា (History)"),
                    Map.of("id", "ភូមិវិទ្យា (Geography)", "name", "ភូមិវិទ្យា (Geography)"),
                    Map.of("id", "សីលធម៌-ពលរដ្ឋ (Civics)", "name", "សីលធម៌-ពលរដ្ឋ (Civics)"),
                    Map.of("id", "ផែនដីវិទ្យា (Earth Science)", "name", "ផែនដីវិទ្យា (Earth Science)"),
                    Map.of("id", "ភាសាអង់គ្លេស (English)", "name", "ភាសាអង់គ្លេស (English)"),
                    Map.of("id", "ព័ត៌មានវិទ្យា (ICT)", "name", "ព័ត៌មានវិទ្យា (ICT)"),
                    Map.of("id", "អប់រំកាយ (PE)", "name", "អប់រំកាយ (PE)"));
        }
        return list;
    }
}
