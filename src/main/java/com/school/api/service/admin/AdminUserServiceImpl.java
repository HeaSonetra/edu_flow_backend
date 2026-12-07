package com.school.api.service.admin;

import com.school.api.dto.UserDto;
import com.school.api.dto.admin.CreateStudentRequest;
import com.school.api.dto.admin.CreateTeacherRequest;
import com.school.api.dto.admin.CreateUserRequest;
import com.school.api.dto.admin.UpdateUserRequest;
import com.school.api.entity.Role;
import com.school.api.entity.Student;
import com.school.api.entity.Teacher;
import com.school.api.entity.User;
import com.school.api.mapper.UserMapper;
import com.school.api.repository.StudentRepository;
import com.school.api.repository.TeacherRepository;
import com.school.api.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminUserServiceImpl implements AdminUserService {

    private final UserRepository userRepository;
    private final TeacherRepository teacherRepository;
    private final StudentRepository studentRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    @Override
    @Transactional
    public UserDto createUser(CreateUserRequest request) {
        User user = buildUserFromRequest(request);
        user = userRepository.saveAndFlush(user);
        return userMapper.toDto(user);
    }

    @Override
    @Transactional
    public UserDto createTeacher(CreateTeacherRequest request) {
        // Enforce the Teacher role
        request.setRole(Role.TEACHER);
        User user = buildUserFromRequest(request);
        user = userRepository.saveAndFlush(user);

        Teacher teacher = Teacher.builder()
                .user(user)
                .employeeId(request.getEmployeeId())
                .department(request.getDepartment())
                .gender(request.getGender() != null && !request.getGender().isEmpty() ? request.getGender() : "Male")
                .build();
        teacherRepository.save(teacher);

        return userMapper.toDto(user);
    }

    @Override
    @Transactional
    public UserDto createStudent(CreateStudentRequest request) {
        // Enforce the Student role
        request.setRole(Role.STUDENT);
        User user = buildUserFromRequest(request);
        user = userRepository.saveAndFlush(user);

        String genStudentId = request.getStudentId();
        if (genStudentId == null || genStudentId.isEmpty()) {
            genStudentId = "STU" + System.currentTimeMillis();
        }

        Student student = Student.builder()
                .user(user)
                .studentId(genStudentId)
                .dateOfBirth(request.getDateOfBirth())
                .gender(request.getGender())
                .parentPhone(request.getParentPhone())
                .build();
        studentRepository.save(student);

        return userMapper.toDto(user);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserDto> getAllUsers() {
        return userRepository.findAll().stream()
                .map(userMapper::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public UserDto updateUser(UUID id, UpdateUserRequest request) {
        User user = userRepository.findById(id).orElseThrow(() -> new RuntimeException("User not found"));
        if (request.getFirstName() != null)
            user.setFirstName(request.getFirstName());
        if (request.getLastName() != null)
            user.setLastName(request.getLastName());
        if (request.getPhone() != null)
            user.setPhone(request.getPhone());
        if (request.getActive() != null)
            user.setActive(request.getActive());
        if (request.getRole() != null)
            user.setRole(request.getRole());

        if (request.getPassword() != null && !request.getPassword().trim().isEmpty()) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
        }

        user = userRepository.save(user);
        return userMapper.toDto(user);
    }

    @Override
    @Transactional
    public void deleteUser(UUID id) {
        // Simple delete for now. In production, consider soft-delete.
        userRepository.deleteById(id);
    }

    private User buildUserFromRequest(CreateUserRequest request) {
        String rawEmail = request.getEmail();
        if (rawEmail != null && !rawEmail.isEmpty()) {
            if (userRepository.findByEmail(rawEmail).isPresent()) {
                throw new RuntimeException("Email already exists");
            }
        } else {
            // Generate a safe unique local email for database Not-Null requirement
            rawEmail = request.getUsername() + "@eduflow.local";
        }

        String rawPassword = request.getPassword();
        if (rawPassword == null || rawPassword.isEmpty()) {
            rawPassword = "Password123!"; // default initial password
        }

        return User.builder()
                .username(request.getUsername())
                .email(rawEmail)
                .phone(request.getPhone())
                .password(passwordEncoder.encode(rawPassword))
                .role(request.getRole())
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .active(true)
                .build();
    }
}
