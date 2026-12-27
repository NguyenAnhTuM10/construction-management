package com.example.construction_management.identity.application.dto;

import lombok.Data;

@Data
public class UpdateUserEmployeeRequest {

    /** null là gỡ nhân viên khỏi tài khoản. */
    private Long employeeId;
}
