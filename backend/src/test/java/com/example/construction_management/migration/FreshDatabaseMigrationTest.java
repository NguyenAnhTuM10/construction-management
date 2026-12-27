package com.example.construction_management.migration;

import com.example.construction_management.support.MySqlContainerTest;

/**
 * AC A1 và nửa sau A5: database trống thì Flyway chạy từ V1 và dựng đủ bảng; chạy lại thì không có migration nào.
 */
class FreshDatabaseMigrationTest extends MySqlContainerTest {
    // tester điền
}
