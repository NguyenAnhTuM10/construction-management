package com.example.construction_management.support;

import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Nhớ id lớn nhất của từng bảng để sau test xóa đúng những dòng test đã thêm, kể cả dòng do API tạo. */
public final class DatabaseSnapshot {

    private final JdbcTemplate jdbc;
    private final Map<String, Long> lastIds = new LinkedHashMap<>();

    public DatabaseSnapshot(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        tables(jdbc).forEach(table -> lastIds.put(table,
                jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) FROM `" + table + "`", Long.class)));
    }

    public void deleteNewRows() {
        jdbc.execute((ConnectionCallback<Void>) connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute("SET FOREIGN_KEY_CHECKS = 0");
                try {
                    for (Map.Entry<String, Long> table : lastIds.entrySet()) {
                        statement.execute("DELETE FROM `" + table.getKey() + "` WHERE id > " + table.getValue());
                    }
                } finally {
                    statement.execute("SET FOREIGN_KEY_CHECKS = 1");
                }
            }
            return null;
        });
    }

    /** Tổng kiểm của mọi bảng: khác nhau nghĩa là có dòng bị thêm, sửa hoặc xóa. */
    public static Map<String, Long> checksums(JdbcTemplate jdbc) {
        Map<String, Long> checksums = new LinkedHashMap<>();
        tables(jdbc).forEach(table -> checksums.put(table,
                jdbc.query("CHECKSUM TABLE `" + table + "`", rs -> {
                    rs.next();
                    return rs.getLong(2);
                })));
        return checksums;
    }

    private static List<String> tables(JdbcTemplate jdbc) {
        return jdbc.queryForList("""
                SELECT table_name FROM information_schema.tables
                WHERE table_schema = DATABASE() AND table_name <> 'flyway_schema_history' ORDER BY table_name""",
                String.class);
    }
}
