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
    /** Bộ đếm mã phiếu không thêm dòng mà tăng tại chỗ, nên phải nhớ số cũ để trả lại. */
    private final Map<String, Long> counters = new LinkedHashMap<>();

    public DatabaseSnapshot(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        tablesWithId(jdbc).forEach(table -> lastIds.put(table,
                jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) FROM `" + table + "`", Long.class)));
        jdbc.query("SELECT prefix, last_number FROM document_counters", row -> {
            counters.put(row.getString(1), row.getLong(2));
        });
    }

    public void deleteNewRows() {
        jdbc.execute((ConnectionCallback<Void>) connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute("SET FOREIGN_KEY_CHECKS = 0");
                try {
                    for (Map.Entry<String, Long> table : lastIds.entrySet()) {
                        statement.execute("DELETE FROM `" + table.getKey() + "` WHERE id > " + table.getValue());
                    }
                    // Hai bảng này không có cột id: dòng mới là dòng của sản phẩm, đơn mới
                    statement.execute("DELETE FROM product_stock WHERE product_id > " + lastIds.get("products"));
                    statement.execute("DELETE FROM stock_reservations WHERE order_id > " + lastIds.get("orders"));
                } finally {
                    statement.execute("SET FOREIGN_KEY_CHECKS = 1");
                }
            }
            return null;
        });
        counters.forEach((prefix, number) ->
                jdbc.update("UPDATE document_counters SET last_number = ? WHERE prefix = ?", number, prefix));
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

    private static List<String> tablesWithId(JdbcTemplate jdbc) {
        return jdbc.queryForList("""
                SELECT table_name FROM information_schema.columns
                WHERE table_schema = DATABASE() AND column_name = 'id' ORDER BY table_name""",
                String.class);
    }
}
