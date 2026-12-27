package com.example.construction_management.shared.security;

/** Người đang gọi API. Service hỏi qua đây, không tự đọc SecurityContextHolder. */
public interface CurrentUser {

    String username();

    boolean hasAnyRole(RoleName... roles);
}
