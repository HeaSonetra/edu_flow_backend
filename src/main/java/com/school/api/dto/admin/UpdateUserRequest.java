package com.school.api.dto.admin;

import com.school.api.entity.Role;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UpdateUserRequest {
    private String firstName;
    private String lastName;
    private String phone;
    private Boolean active;
    private Role role;
    private String password;
}
