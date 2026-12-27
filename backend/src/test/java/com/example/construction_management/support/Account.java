package com.example.construction_management.support;

/** Tài khoản do test tạo; {@code employeeId} null là chưa gắn nhân viên. */
public record Account(long id, String username, String password, Long employeeId) {
}
