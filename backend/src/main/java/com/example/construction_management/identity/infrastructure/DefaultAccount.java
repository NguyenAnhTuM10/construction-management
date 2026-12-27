package com.example.construction_management.identity.infrastructure;

import com.example.construction_management.shared.security.RoleName;

/** Tài khoản mẫu cho môi trường dev. Mật khẩu này công khai, nên nơi khác còn dùng thì phải cảnh báo. */
enum DefaultAccount {
    ADMIN("admin1", "admin123", RoleName.ADMIN, null),
    SALE("sale1", "sale123", RoleName.SALE, "Nhân viên bán hàng mẫu"),
    ACCOUNTANT("accountant1", "accountant123", RoleName.ACCOUNTANT, "Kế toán mẫu"),
    WAREHOUSE("warehouse1", "warehouse123", RoleName.WAREHOUSE, "Thủ kho mẫu");

    final String username;
    final String password;
    final RoleName role;
    /** null: tài khoản không cần nhân viên. */
    final String employeeName;

    DefaultAccount(String username, String password, RoleName role, String employeeName) {
        this.username = username;
        this.password = password;
        this.role = role;
        this.employeeName = employeeName;
    }
}
