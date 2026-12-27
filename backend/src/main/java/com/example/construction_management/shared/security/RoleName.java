package com.example.construction_management.shared.security;

/** Năm vai trò của hệ thống. Tên trùng với cột {@code roles.name}. */
public enum RoleName {
    ADMIN,
    SALE,
    ACCOUNTANT,
    WAREHOUSE,
    /** Chỉ có hồ sơ và công việc của mình. */
    USER
}
