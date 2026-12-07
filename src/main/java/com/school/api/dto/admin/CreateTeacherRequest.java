package com.school.api.dto.admin;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class CreateTeacherRequest extends CreateUserRequest {
    @NotBlank(message = "Employee ID is required")
    private String employeeId;

    private String department;

    private String gender = "Male";
}
