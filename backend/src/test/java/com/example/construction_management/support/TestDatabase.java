package com.example.construction_management.support;

import org.flywaydb.core.Flyway;
import org.testcontainers.containers.MySQLContainer;

import javax.sql.DataSource;
import java.util.Map;

/**
 * Một database tạm, tên riêng, nằm trong container dùng chung. Mỗi test nâng cấp tự tạo một cái nên không ảnh hưởng nhau.
 */
public final class TestDatabase {

    private final String name;
    private final DataSource dataSource;

    private TestDatabase(String name, DataSource dataSource) {
        this.name = name;
        this.dataSource = dataSource;
    }

    /** Database trống, chưa có bảng nào. */
    public static TestDatabase empty(MySQLContainer<?> mysql) {
        throw new UnsupportedOperationException("tester điền");
    }

    /** Database của bản cũ: nạp {@code legacy/schema-1fc6222.sql}, chưa có dữ liệu. */
    public static TestDatabase legacy(MySQLContainer<?> mysql) {
        throw new UnsupportedOperationException("tester điền");
    }

    /** Database của bản cũ, có dữ liệu mẫu: nạp thêm {@code legacy/seed-1fc6222.sql}. */
    public static TestDatabase legacyWithData(MySQLContainer<?> mysql) {
        throw new UnsupportedOperationException("tester điền");
    }

    /** Flyway trỏ vào database này, giữ nguyên mọi cấu hình của ứng dụng (baseline, thư mục migration...). */
    public Flyway flywayLike(Flyway applicationFlyway) {
        throw new UnsupportedOperationException("tester điền");
    }

    public void execute(String sql) {
        throw new UnsupportedOperationException("tester điền");
    }

    /** Số dòng của từng bảng, không tính bảng lịch sử của Flyway. */
    public Map<String, Long> rowCounts() {
        throw new UnsupportedOperationException("tester điền");
    }

    public String jdbcUrl(MySQLContainer<?> mysql) {
        throw new UnsupportedOperationException("tester điền");
    }

    public String name() {
        return name;
    }

    public DataSource dataSource() {
        return dataSource;
    }
}
