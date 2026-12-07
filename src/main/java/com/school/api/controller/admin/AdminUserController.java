package com.school.api.controller.admin;

import com.school.api.common.ApiResponse;
import com.school.api.dto.UserDto;
import com.school.api.dto.admin.CreateStudentRequest;
import com.school.api.dto.admin.CreateTeacherRequest;
import com.school.api.dto.admin.CreateUserRequest;
import com.school.api.dto.admin.UpdateUserRequest;
import com.school.api.service.admin.AdminUserService;

import java.util.List;
import java.util.UUID;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class AdminUserController {

    private final AdminUserService adminUserService;

    @PostMapping("/users/create")
    public ResponseEntity<ApiResponse<UserDto>> createUser(@Valid @RequestBody CreateUserRequest request) {
        UserDto userDto = adminUserService.createUser(request);
        return ResponseEntity.ok(ApiResponse.success(userDto, "User created successfully"));
    }

    @PostMapping("/teachers")
    public ResponseEntity<ApiResponse<UserDto>> createTeacher(@Valid @RequestBody CreateTeacherRequest request) {
        UserDto userDto = adminUserService.createTeacher(request);
        return ResponseEntity.ok(ApiResponse.success(userDto, "Teacher created successfully"));
    }

    @PostMapping("/students")
    public ResponseEntity<ApiResponse<UserDto>> createStudent(@Valid @RequestBody CreateStudentRequest request) {
        UserDto userDto = adminUserService.createStudent(request);
        return ResponseEntity.ok(ApiResponse.success(userDto, "Student created successfully"));
    }

    @GetMapping("/users")
    public ResponseEntity<ApiResponse<List<UserDto>>> getAllUsers() {
        List<UserDto> users = adminUserService.getAllUsers();
        return ResponseEntity.ok(ApiResponse.success(users, "Users retrieved successfully"));
    }

    @PutMapping("/users/{id}")
    public ResponseEntity<ApiResponse<UserDto>> updateUser(@PathVariable UUID id,
            @Valid @RequestBody UpdateUserRequest request) {
        UserDto userDto = adminUserService.updateUser(id, request);
        return ResponseEntity.ok(ApiResponse.success(userDto, "User updated successfully"));
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteUser(@PathVariable UUID id) {
        adminUserService.deleteUser(id);
        return ResponseEntity.ok(ApiResponse.success(null, "User deleted successfully"));
    }
}
