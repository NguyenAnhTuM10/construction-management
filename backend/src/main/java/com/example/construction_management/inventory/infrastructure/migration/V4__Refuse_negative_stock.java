package com.example.construction_management.inventory.infrastructure.migration;

import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** Dừng nâng cấp trước khi đổi schema nếu kho nào đó đang có số âm, và nói rõ kho, sản phẩm, số lượng (AC E5). */
@Component
@SuppressWarnings("java:S101") // Flyway đọc số phiên bản từ tên lớp
class V4__Refuse_negative_stock extends BaseJavaMigration {

    private static final int LISTED_ROWS = 20;

    @Override
    public void migrate(Context context) throws SQLException {
        Connection connection = context.getConnection();
        if (!hasBalanceTable(connection)) {
            return;
        }
        long total = countNegative(connection);
        if (total > 0) {
            throw new FlywayException(describe(connection, total));
        }
    }

    private static boolean hasBalanceTable(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("""
                     SELECT 1 FROM information_schema.tables
                     WHERE table_schema = DATABASE() AND table_name = 'inventory_balances'""")) {
            return rows.next();
        }
    }

    private static long countNegative(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM inventory_balances WHERE quantity < 0")) {
            rows.next();
            return rows.getLong(1);
        }
    }

    private static String describe(Connection connection, long total) throws SQLException {
        StringBuilder message = new StringBuilder("Không nâng cấp được: có ").append(total)
                .append(" dòng tồn kho đang âm. Chưa có dữ liệu nào bị sửa. Sửa số trong inventory_balances, ")
                .append("xóa dòng lỗi trong flyway_schema_history rồi chạy lại (xem README, mục Database).");
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("""
                     SELECT w.code, p.code, b.quantity
                     FROM inventory_balances b
                              LEFT JOIN warehouses w ON w.id = b.warehouse_id
                              LEFT JOIN products p ON p.id = b.product_id
                     WHERE b.quantity < 0
                     ORDER BY w.code, p.code
                     LIMIT\s""" + LISTED_ROWS)) {
            while (rows.next()) {
                message.append("\n  kho ").append(rows.getString(1))
                        .append(", sản phẩm ").append(rows.getString(2))
                        .append(": ").append(rows.getInt(3));
            }
        }
        if (total > LISTED_ROWS) {
            message.append("\n  ... và ").append(total - LISTED_ROWS).append(" dòng nữa");
        }
        return message.toString();
    }
}
