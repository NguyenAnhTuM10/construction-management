package com.example.construction_management.support;

import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Bất biến của tồn kho (BR-K2, BR-K7): đúng sau mọi thao tác, dù thành công hay bị từ chối. */
public final class StockInvariants {

    private StockInvariants() {
    }

    public static void assertHolds(JdbcTemplate jdbc) {
        assertNone(jdbc, "sản phẩm lệch giữa bảng tồn, các kho, lượt giữ và sổ", """
                SELECT * FROM (
                    SELECT p.id AS product_id,
                        COALESCE(s.on_hand, -1) AS on_hand,
                        (SELECT COALESCE(SUM(quantity), 0) FROM inventory_balances b WHERE b.product_id = p.id) AS in_warehouses,
                        (SELECT COALESCE(SUM(on_hand_change), 0) FROM stock_movements m WHERE m.product_id = p.id) AS on_hand_moved,
                        COALESCE(s.reserved, -1) AS reserved,
                        (SELECT COALESCE(SUM(quantity), 0) FROM stock_reservations r WHERE r.product_id = p.id) AS held,
                        (SELECT COALESCE(SUM(reserved_change), 0) FROM stock_movements m WHERE m.product_id = p.id) AS reserved_moved
                    FROM products p LEFT JOIN product_stock s ON s.product_id = p.id) t
                WHERE on_hand <> in_warehouses OR on_hand <> on_hand_moved
                    OR reserved <> held OR reserved <> reserved_moved""");

        assertNone(jdbc, "tồn của một kho lệch với sổ", """
                SELECT * FROM (
                    SELECT b.warehouse_id, b.product_id, b.quantity,
                        (SELECT COALESCE(SUM(on_hand_change), 0) FROM stock_movements m
                         WHERE m.product_id = b.product_id AND m.warehouse_id = b.warehouse_id) AS moved
                    FROM inventory_balances b) t
                WHERE quantity <> moved""");

        // Đơn RESERVED: phần còn giữ cộng phần đã xuất bằng đúng dòng hàng, theo cả hai chiều
        assertNone(jdbc, "đơn RESERVED có lượt giữ không khớp dòng hàng", """
                SELECT * FROM (
                    SELECT o.id AS order_id, k.product_id,
                        (SELECT COALESCE(SUM(quantity), 0) FROM order_items i
                         WHERE i.order_id = o.id AND i.product_id = k.product_id) AS ordered,
                        (SELECT COALESCE(SUM(quantity), 0) FROM stock_reservations r
                         WHERE r.order_id = o.id AND r.product_id = k.product_id) AS held,
                        (SELECT COALESCE(SUM(ti.quantity), 0) FROM inventory_transaction_items ti
                         JOIN inventory_transactions t ON t.id = ti.transaction_id
                         WHERE t.order_id = o.id AND t.type = 'OUT' AND t.status = 'COMPLETED'
                           AND ti.product_id = k.product_id) AS issued
                    FROM orders o
                    JOIN (SELECT order_id, product_id FROM order_items
                          UNION SELECT order_id, product_id FROM stock_reservations) k ON k.order_id = o.id
                    WHERE o.stock_status = 'RESERVED') t
                WHERE ordered <> held + issued""");

        assertNone(jdbc, "đơn không còn RESERVED mà vẫn giữ hàng", """
                SELECT r.order_id, r.product_id, r.quantity, o.stock_status
                FROM stock_reservations r JOIN orders o ON o.id = r.order_id
                WHERE r.quantity > 0 AND (o.stock_status IS NULL OR o.stock_status <> 'RESERVED')""");
    }

    private static void assertNone(JdbcTemplate jdbc, String what, String sql) {
        List<Map<String, Object>> rows = jdbc.queryForList(sql);
        assertThat(rows).as(what).isEmpty();
    }
}
