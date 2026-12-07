package com.school.api.controller;

import com.school.api.common.ApiResponse;
import com.school.api.entity.Student;
import com.school.api.entity.Teacher;
import com.school.api.entity.User;
import com.school.api.entity.SchoolClass;
import com.school.api.repository.StudentRepository;
import com.school.api.repository.TeacherRepository;
import com.school.api.repository.UserRepository;
import com.school.api.repository.SchoolClassRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/people")
@RequiredArgsConstructor
public class PeopleController {

    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final UserRepository userRepository;
    private final SchoolClassRepository schoolClassRepository;
    private final PasswordEncoder passwordEncoder;
    private final com.school.api.service.EmailService emailService;

    @GetMapping("/students")
    public ResponseEntity<ApiResponse<Object>> getStudents(@RequestParam(required = false) String classId) {
        // ... (unchanged)
        List<Student> students;
        if (classId != null && !classId.isEmpty()) {
            students = studentRepository.findBySchoolClass_ClassName(classId);
        } else {
            students = studentRepository.findAll();
        }

        List<Map<String, Object>> responseList = students.stream().map(s -> {
            Map<String, Object> map = new HashMap<>();
            map.put("id", s.getId().toString()); // Use the REAL UUID!
            map.put("studentId", s.getStudentId()); // Pass the string STU-001 ID correctly
            map.put("userId", s.getUser().getId().toString());
            map.put("name", s.getUser().getFirstName() + " " + s.getUser().getLastName());
            map.put("email", s.getUser().getEmail());
            map.put("phone", s.getUser().getPhone() != null ? s.getUser().getPhone() : (s.getParentPhone() != null ? s.getParentPhone() : ""));
            map.put("gender", s.getGender() != null ? s.getGender() : "Unknown");
            map.put("classId", s.getSchoolClass() != null ? s.getSchoolClass().getClassName() : "");
            map.put("status", s.getUser().isActive() ? "Active" : "Inactive");
            map.put("grade", s.getPerformanceGrade() != null ? s.getPerformanceGrade() : "N/A");
            return map;
        }).collect(Collectors.toList());

        return ResponseEntity.ok(ApiResponse.success(responseList, "Get students successfully"));
    }

    @GetMapping("/teachers")
    public ResponseEntity<ApiResponse<Object>> getTeachers() {
        // ... (unchanged)
        List<Teacher> teachers = teacherRepository.findAll();
        List<Map<String, Object>> responseList = teachers.stream().map(t -> {
            Map<String, Object> map = new HashMap<>();
            map.put("id", t.getId().toString()); // REAL Teacher UUID
            map.put("employeeId", t.getEmployeeId());
            map.put("firstName", t.getUser().getFirstName());
            map.put("lastName", t.getUser().getLastName());
            map.put("name", t.getUser().getFirstName() + " " + t.getUser().getLastName());
            map.put("department", t.getDepartment() != null ? t.getDepartment() : "General");
            map.put("gender", t.getGender() != null ? t.getGender() : "Male");
            map.put("status", t.getUser().isActive() ? "Active" : "Inactive");
            map.put("email", t.getUser().getEmail());
            return map;
        }).collect(Collectors.toList());

        return ResponseEntity.ok(ApiResponse.success(responseList, "Get teachers successfully"));
    }

    @PostMapping("/students")
    public ResponseEntity<ApiResponse<Object>> createStudent(@RequestBody Map<String, Object> payload) {
        String name = (String) payload.get("name");
        if (name == null || name.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Student name is required."));
        }

        String gender = (String) payload.get("gender");
        if (gender == null || gender.trim().isEmpty() || gender.equals("-")) {
            gender = "Male";
        }

        String grade = (String) payload.get("grade");
        if (grade == null || grade.trim().isEmpty()) {
            grade = "-";
        }

        String classIdStr = (String) payload.get("classId");
        SchoolClass sc = null;
        if (classIdStr != null && !classIdStr.trim().isEmpty()) {
            try {
                sc = schoolClassRepository.findById(java.util.UUID.fromString(classIdStr)).orElse(null);
            } catch (Exception ignored) {}
            if (sc == null) {
                sc = schoolClassRepository.findByClassName(classIdStr).orElse(null);
            }
        }
        if (sc == null) {
            List<SchoolClass> allClasses = schoolClassRepository.findAll();
            if (!allClasses.isEmpty()) {
                sc = allClasses.get(0);
                classIdStr = sc.getClassName();
            }
        }

        String studentId = (String) payload.get("studentId");
        if (studentId == null || studentId.trim().isEmpty()) {
            studentId = "STU" + System.currentTimeMillis();
        } else {
            studentId = studentId.trim();
        }

        String phone = (String) payload.get("phone");
        if (phone == null && payload.get("parentPhone") != null) {
            phone = (String) payload.get("parentPhone");
        }
        String cleanPhone = (phone != null && !phone.trim().isEmpty()) ? phone.trim() : null;

        String email = (String) payload.get("email");
        boolean hasRealEmail = email != null && !email.trim().isEmpty();
        if (!hasRealEmail) {
            email = studentId.toLowerCase() + "@eduflow.local";
        }
        if (userRepository.findByEmail(email).isPresent()) {
            email = studentId.toLowerCase() + "_" + System.currentTimeMillis() + "@eduflow.local";
        }

        String[] parts = name.trim().split(" ", 2);
        String firstName = parts[0];
        String lastName = parts.length > 1 ? parts[1] : "";

        // Generate strong password
        String randomPassword = java.util.UUID.randomUUID().toString().substring(0, 8) + "X@y!";

        User u = User.builder()
                .username(studentId.toLowerCase())
                .email(email)
                .phone(cleanPhone)
                .password(passwordEncoder.encode(randomPassword))
                .role(com.school.api.entity.Role.STUDENT)
                .firstName(firstName)
                .lastName(lastName)
                .active(true)
                .build();
        userRepository.save(u);

        Student s = Student.builder()
                .user(u)
                .studentId(studentId)
                .schoolClass(sc)
                .gender(gender)
                .performanceGrade(grade)
                .parentPhone(cleanPhone)
                .build();
        studentRepository.save(s);

        // Send email only if a real non-local email was supplied
        if (hasRealEmail) {
            try {
                emailService.sendWelcomeStudentEmail(email, studentId, randomPassword);
            } catch (Exception ignored) {}
        }

        Map<String, Object> res = new HashMap<>();
        res.put("id", s.getId().toString());
        res.put("studentId", studentId);
        res.put("email", email);
        res.put("phone", cleanPhone != null ? cleanPhone : "");
        res.put("name", name.trim());
        res.put("gender", gender);
        res.put("classId", sc != null ? sc.getClassName() : "");
        res.put("status", "Active");
        res.put("grade", grade);

        return ResponseEntity.ok(ApiResponse.success(res, "Student created successfully in PostgreSQL!"));
    }

    @PostMapping("/students/{studentIdentifier}/toggle-status")
    public ResponseEntity<ApiResponse<Object>> toggleStudentStatus(@PathVariable String studentIdentifier) {
        java.util.Optional<Student> studentOpt;
        try {
            studentOpt = studentRepository.findById(java.util.UUID.fromString(studentIdentifier));
        } catch (IllegalArgumentException e) {
            studentOpt = studentRepository.findByStudentId(studentIdentifier);
        }

        if (studentOpt.isEmpty()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Student not found"));
        }

        Student s = studentOpt.get();
        User u = s.getUser();
        u.setActive(!u.isActive());
        userRepository.save(u);

        String newStatus = u.isActive() ? "Active" : "Inactive";
        return ResponseEntity.ok(ApiResponse.success(newStatus, "Student status updated to " + newStatus));
    }

    @PutMapping("/students/{studentIdentifier}")
    public ResponseEntity<ApiResponse<Object>> updateStudent(@PathVariable String studentIdentifier,
            @RequestBody Map<String, Object> payload) {
        java.util.Optional<Student> studentOpt;
        try {
            studentOpt = studentRepository.findById(java.util.UUID.fromString(studentIdentifier));
        } catch (IllegalArgumentException e) {
            studentOpt = studentRepository.findByStudentId(studentIdentifier);
        }

        if (studentOpt.isEmpty()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Student not found"));
        }

        Student s = studentOpt.get();
        User u = s.getUser();

        if (payload.containsKey("name")) {
            String name = (String) payload.get("name");
            String[] parts = name.split(" ", 2);
            u.setFirstName(parts[0]);
            u.setLastName(parts.length > 1 ? parts[1] : "");
        }
        if (payload.containsKey("email")) {
            u.setEmail((String) payload.get("email"));
        }
        if (payload.containsKey("phone")) {
            String p = (String) payload.get("phone");
            String cleanP = (p != null && !p.trim().isEmpty()) ? p.trim() : null;
            u.setPhone(cleanP);
            s.setParentPhone(cleanP);
        }
        userRepository.save(u);

        if (payload.containsKey("gender")) {
            s.setGender((String) payload.get("gender"));
        }
        if (payload.containsKey("grade")) {
            s.setPerformanceGrade((String) payload.get("grade"));
        }
        if (payload.containsKey("classId")) {
            String classIdStr = (String) payload.get("classId");
            SchoolClass sc = schoolClassRepository.findByClassName(classIdStr).orElse(null);
            if (sc != null) {
                s.setSchoolClass(sc);
            }
        }
        studentRepository.save(s);

        return ResponseEntity.ok(ApiResponse.success(null, "Student updated successfully"));
    }
}
