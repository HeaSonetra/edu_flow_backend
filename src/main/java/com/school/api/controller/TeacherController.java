package com.school.api.controller;

import com.school.api.common.ApiResponse;
import com.school.api.dto.TeacherProfileResponse;
import com.school.api.entity.Teacher;
import com.school.api.repository.TeacherRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import com.school.api.dto.UpdateTeacherProfileRequest;
import com.school.api.repository.UserRepository;
import com.school.api.entity.User;
import com.school.api.service.CloudinaryService;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/teachers")
@RequiredArgsConstructor
public class TeacherController {

    private final TeacherRepository teacherRepository;
    private final UserRepository userRepository;
    private final com.school.api.repository.ClassScheduleSlotRepository classScheduleSlotRepository;
    private final CloudinaryService cloudinaryService;

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<TeacherProfileResponse>> getMyProfile() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth != null ? auth.getName() : "";
        Optional<Teacher> teacherOpt = teacherRepository.findByUser_Email(email);

        if (teacherOpt.isEmpty()) {
            return ResponseEntity.status(404).body(ApiResponse.error("Teacher profile not found"));
        }

        Teacher teacher = teacherOpt.get();
        TeacherProfileResponse response = TeacherProfileResponse.builder()
                .id(teacher.getId())
                .username(teacher.getUser().getUsername())
                .email(teacher.getUser().getEmail())
                .phone(teacher.getUser().getPhone())
                .role(teacher.getUser().getRole())
                .firstName(teacher.getUser().getFirstName())
                .lastName(teacher.getUser().getLastName())
                .active(teacher.getUser().isActive())
                .employeeId(teacher.getEmployeeId())
                .department(teacher.getDepartment())
                .gender(teacher.getGender() != null ? teacher.getGender() : "Male")
                .profileImageUrl(teacher.getUser().getProfileImageUrl())
                .build();

        return ResponseEntity.ok(ApiResponse.success(response, "Teacher profile fetched successfully"));
    }

    @PutMapping("/me")
    public ResponseEntity<ApiResponse<TeacherProfileResponse>> updateMyProfile(
            @RequestBody UpdateTeacherProfileRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth != null ? auth.getName() : "";
        Optional<Teacher> teacherOpt = teacherRepository.findByUser_Email(email);

        if (teacherOpt.isEmpty()) {
            return ResponseEntity.status(404).body(ApiResponse.error("Teacher profile not found"));
        }

        Teacher teacher = teacherOpt.get();
        User user = teacher.getUser();

        if (request.getFirstName() != null)
            user.setFirstName(request.getFirstName());
        if (request.getLastName() != null)
            user.setLastName(request.getLastName());
        if (request.getPhone() != null)
            user.setPhone(request.getPhone());
        if (request.getDepartment() != null)
            teacher.setDepartment(request.getDepartment());
        if (request.getGender() != null)
            teacher.setGender(request.getGender());
        if (request.getProfileImageUrl() != null)
            user.setProfileImageUrl(request.getProfileImageUrl());

        userRepository.save(user);
        teacherRepository.save(teacher);

        TeacherProfileResponse response = TeacherProfileResponse.builder()
                .id(teacher.getId())
                .username(teacher.getUser().getUsername())
                .email(teacher.getUser().getEmail())
                .phone(teacher.getUser().getPhone())
                .role(teacher.getUser().getRole())
                .firstName(teacher.getUser().getFirstName())
                .lastName(teacher.getUser().getLastName())
                .active(teacher.getUser().isActive())
                .employeeId(teacher.getEmployeeId())
                .department(teacher.getDepartment())
                .gender(teacher.getGender() != null ? teacher.getGender() : "Male")
                .profileImageUrl(teacher.getUser().getProfileImageUrl())
                .build();

        return ResponseEntity.ok(ApiResponse.success(response, "Teacher profile updated successfully"));
    }

    @PostMapping("/me/avatar")
    public ResponseEntity<ApiResponse<TeacherProfileResponse>> uploadAvatar(@RequestParam("file") MultipartFile file) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth != null ? auth.getName() : "";
        Optional<Teacher> teacherOpt = teacherRepository.findByUser_Email(email);

        if (teacherOpt.isEmpty()) {
            return ResponseEntity.status(404).body(ApiResponse.error("Teacher profile not found"));
        }

        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("File is empty"));
        }

        try {
            String fileUrl = cloudinaryService.uploadImage(file, "eduflow/avatars");

            Teacher teacher = teacherOpt.get();
            User user = teacher.getUser();
            user.setProfileImageUrl(fileUrl);
            userRepository.save(user);

            TeacherProfileResponse response = TeacherProfileResponse.builder()
                    .id(teacher.getId())
                    .username(teacher.getUser().getUsername())
                    .email(teacher.getUser().getEmail())
                    .phone(teacher.getUser().getPhone())
                    .role(teacher.getUser().getRole())
                    .firstName(teacher.getUser().getFirstName())
                    .lastName(teacher.getUser().getLastName())
                    .active(teacher.getUser().isActive())
                    .employeeId(teacher.getEmployeeId())
                    .department(teacher.getDepartment())
                    .profileImageUrl(teacher.getUser().getProfileImageUrl())
                    .build();

            return ResponseEntity.ok(ApiResponse.success(response, "Avatar uploaded successfully"));
        } catch (IOException e) {
            return ResponseEntity.status(500).body(ApiResponse.error("Could not upload file: " + e.getMessage()));
        }
    }

    @GetMapping("/{teacherIdentifier}/schedule")
    public ResponseEntity<ApiResponse<java.util.List<java.util.Map<String, Object>>>> getTeacherSchedule(
            @PathVariable String teacherIdentifier) {
        Teacher teacher = null;
        try {
            teacher = teacherRepository.findById(UUID.fromString(teacherIdentifier)).orElse(null);
        } catch (IllegalArgumentException e) {
            teacher = teacherRepository.findByEmployeeId(teacherIdentifier).orElse(null);
        }
        if (teacher == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Teacher not found"));
        }

        UUID teacherId = teacher.getId();
        java.util.List<com.school.api.entity.ClassScheduleSlot> slots = classScheduleSlotRepository.findAll().stream()
                .filter(s -> s.getTeacher() != null && s.getTeacher().getId().equals(teacherId))
                .toList();

        java.util.List<java.util.Map<String, Object>> result = new java.util.ArrayList<>();
        for (com.school.api.entity.ClassScheduleSlot slot : slots) {
            java.util.Map<String, Object> m = new java.util.HashMap<>();
            m.put("slotId", slot.getId().toString());
            m.put("subject", slot.getSubject());
            m.put("dayOfWeek", slot.getDayOfWeek() != null ? slot.getDayOfWeek() : "Monday");
            m.put("scheduleTime", slot.getScheduleTime());
            String cName = slot.getSchoolClass() != null ? slot.getSchoolClass().getClassName() : "Unknown";
            m.put("classId", cName);
            m.put("className", cName);
            m.put("room", "Room " + cName);
            result.add(m);
        }

        // Also check assignments mapping
        if (teacher.getAssignments() != null) {
            for (com.school.api.entity.TeacherClassMapping mapping : teacher.getAssignments()) {
                if (mapping.getSchoolClass() != null) {
                    String cName = mapping.getSchoolClass().getClassName();
                    boolean exists = result.stream().anyMatch(
                            r -> cName.equals(r.get("className")) &&
                                    mapping.getSubject().equalsIgnoreCase((String) r.get("subject")));
                    if (!exists) {
                        java.util.Map<String, Object> m = new java.util.HashMap<>();
                        m.put("slotId", "map-" + mapping.getId().getClassId());
                        m.put("subject", mapping.getSubject());
                        m.put("dayOfWeek", mapping.getDayOfWeek() != null ? mapping.getDayOfWeek() : "Monday");
                        m.put("scheduleTime", mapping.getScheduleTime() != null ? mapping.getScheduleTime() : "08:00 AM - 09:30 AM");
                        m.put("classId", cName);
                        m.put("className", cName);
                        m.put("room", "Room " + cName);
                        result.add(m);
                    }
                }
            }
        }

        return ResponseEntity.ok(ApiResponse.success(result, "Teacher schedule fetched successfully"));
    }
}
