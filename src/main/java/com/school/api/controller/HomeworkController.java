package com.school.api.controller;

import com.school.api.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/homework")
@RequiredArgsConstructor
public class HomeworkController {

    private final JdbcTemplate jdbcTemplate;

    @GetMapping
    public ResponseEntity<ApiResponse<Object>> getHomeworks(@RequestParam String classId) {
        String sql = "SELECT h.id, h.title, h.description, h.due_date as \"dueDate\" " +
                "FROM homeworks h JOIN classes c ON h.class_id = c.id " +
                "WHERE c.name = ? ORDER BY h.created_at DESC";
        List<Map<String, Object>> records = jdbcTemplate.queryForList(sql, classId);

        return ResponseEntity.ok(ApiResponse.success(records, "Fetched homeworks successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Object>> createHomework(@RequestBody Map<String, Object> payload) {
        String title = (String) payload.get("title");
        String description = (String) payload.get("description");
        String classIdStr = (String) payload.get("classId");
        String dueDate = (String) payload.get("dueDate");

        List<Map<String, Object>> classes = jdbcTemplate.queryForList("SELECT id FROM classes WHERE name = ?",
                classIdStr);
        if (classes.isEmpty())
            return ResponseEntity.badRequest().body(ApiResponse.error("Class not found"));
        UUID classDbId = (UUID) classes.get(0).get("id");

        jdbcTemplate.update("INSERT INTO homeworks (title, description, class_id, due_date) VALUES (?, ?, ?, ?::date)",
                title, description, classDbId, dueDate);

        return ResponseEntity.ok(ApiResponse.success(null, "Homework created"));
    }
}
