package com.example.construction_management.identity.infrastructure;

import com.example.construction_management.shared.security.RoleName;

/** Tài khoản mẫu cho môi trường dev. Mật khẩu này công khai, nên nơi khác còn dùng thì phải cảnh báo. */
enum DefaultAccount {
    ADMIN("admin1", "admin123", RoleName.ADMIN),
    SALE("sale1", "sale123", RoleName.SALE),
    ACCOUNTANT("accountant1", "accountant123", RoleName.ACCOUNTANT),
    WAREHOUSE("warehouse1", "warehouse123", RoleName.WAREHOUSE);

    final String username;
    final String password;
    final RoleName role;

    DefaultAccount(String username, String password, RoleName role) {
        this.username = username;
        this.password = password;
        this.role = role;
    }
}
