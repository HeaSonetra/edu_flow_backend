package com.school.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.school.api.entity.Role;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TeacherProfileResponse {
    private UUID id;
    private String username;
    private String email;
    private String phone;
    private Role role;
    private String firstName;
    private String lastName;
    private boolean active;
    private String employeeId;
    private String department;
    private String gender;
    private String profileImageUrl;
}
