package com.school.api.service.admin;

import com.school.api.dto.UserDto;
import com.school.api.dto.admin.CreateStudentRequest;
import com.school.api.dto.admin.CreateTeacherRequest;
import com.school.api.dto.admin.CreateUserRequest;
import com.school.api.dto.admin.UpdateUserRequest;

import java.util.List;
import java.util.UUID;

public interface AdminUserService {
    UserDto createUser(CreateUserRequest request);

    UserDto createTeacher(CreateTeacherRequest request);

    UserDto createStudent(CreateStudentRequest request);

    List<UserDto> getAllUsers();

    UserDto updateUser(UUID id, UpdateUserRequest request);

    void deleteUser(UUID id);
}
