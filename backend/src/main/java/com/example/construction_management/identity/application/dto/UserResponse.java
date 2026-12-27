package com.example.construction_management.identity.application.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserResponse {
    private Long id;
    private String username;
    private String email;
    private String role;
    private Long employeeId;
    private String employeeName;
    private String departmentName;
    private Boolean locked;
}
