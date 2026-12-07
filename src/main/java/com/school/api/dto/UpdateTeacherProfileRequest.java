package com.school.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateTeacherProfileRequest {
    private String firstName;
    private String lastName;
    private String phone;
    private String department;
    private String gender;
    private String profileImageUrl;
}
