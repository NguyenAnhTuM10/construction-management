package com.example.construction_management.dto.response;

/** Phần của hồ sơ nhân viên mà mọi vai trò được xem danh sách đều thấy. */
public record EmployeeBasicResponse(Long id, String name, Long departmentId, String departmentName) {

    public static EmployeeBasicResponse from(EmployeeResponse employee) {
        return new EmployeeBasicResponse(
                employee.getId(), employee.getName(), employee.getDepartmentId(), employee.getDepartmentName());
    }
}
