package com.school.api.dto.admin;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
public class CreateStudentRequest extends CreateUserRequest {
    private String studentId;

    private LocalDate dateOfBirth;

    private String parentPhone;
    private String gender;
}
