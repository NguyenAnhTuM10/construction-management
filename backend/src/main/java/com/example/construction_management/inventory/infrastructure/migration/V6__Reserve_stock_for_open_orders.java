package com.example.construction_management.inventory.infrastructure.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Giữ hàng cho đơn đang mở và điền stock_status cho mọi đơn cũ (AC E3, E4).
 * Không gọi lớp của ứng dụng: migration phải chạy y như cũ dù code sau này đổi.
 */
@Component
@SuppressWarnings("java:S101") // Flyway đọc số phiên bản từ tên lớp
class V6__Reserve_stock_for_open_orders extends BaseJavaMigration {

    private static final Logger log = LoggerFactory.getLogger(V6__Reserve_stock_for_open_orders.class);

    private static final int BATCH_SIZE = 500;

    private record OldOrder(long id, boolean delivered) {
    }

    @Override
    public void migrate(Context context) throws SQLException {
        Connection connection = context.getConnection();
        releaseCancelled(connection);
        // Đơn cũ trước, để khi thiếu hàng thì đơn đặt trước được giữ
        List<OldOrder> orders = ordersByAge(connection);
        try (Reservations reservations = new Reservations(connection, availableStock(connection))) {
            for (int from = 0; from < orders.size(); from += BATCH_SIZE) {
                List<OldOrder> batch = orders.subList(from, Math.min(from + BATCH_SIZE, orders.size()));
                Map<Long, Map<Long, Long>> remaining = remainingByOrder(connection, batch);
                for (OldOrder order : batch) {
                    reservations.settle(order, remaining.getOrDefault(order.id(), Map.of()));
                }
                reservations.flush();
            }
            reservations.saveReservedTotals();
            log.info("Chuyển tồn kho cho đơn cũ: giữ hàng cho {} đơn, {} đơn thiếu hàng, {} đơn đã giao thiếu phiếu xuất",
                    reservations.reservedOrders, reservations.rejectedOrders, reservations.ordersWithoutSlip);
        }
    }

    private static void releaseCancelled(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("UPDATE orders SET stock_status = 'RELEASED' WHERE status = 'CANCELLED'");
        }
    }

    /** Đơn không có status bị bỏ qua: phép so sánh với NULL không đúng. */
    private static List<OldOrder> ordersByAge(Connection connection) throws SQLException {
        List<OldOrder> orders = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(
                     "SELECT id, status FROM orders WHERE status <> 'CANCELLED' ORDER BY created_date, id")) {
            while (rows.next()) {
                String status = rows.getString(2);
                orders.add(new OldOrder(rows.getLong(1),
                        status.equals("SHIPPING") || status.equals("COMPLETED")));
            }
        }
        return orders;
    }

    private static Map<Long, Long> availableStock(Connection connection) throws SQLException {
        Map<Long, Long> available = new HashMap<>();
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT product_id, on_hand - reserved FROM product_stock")) {
            while (rows.next()) {
                available.put(rows.getLong(1), rows.getLong(2));
            }
        }
        return available;
    }

    /** Số còn phải xuất của từng đơn theo sản phẩm; món đã xuất đủ không có mặt. */
    private static Map<Long, Map<Long, Long>> remainingByOrder(Connection connection, List<OldOrder> batch)
            throws SQLException {
        String ids = placeholders(batch.size());
        Map<Long, Map<Long, Long>> remaining = new HashMap<>();

        forEachLine(connection, batch, """
                SELECT order_id, product_id, SUM(quantity) FROM order_items
                WHERE order_id IN (%s)
                GROUP BY order_id, product_id
                HAVING SUM(quantity) > 0
                ORDER BY order_id, product_id""".formatted(ids),
                (orderId, productId, ordered) -> remaining
                        .computeIfAbsent(orderId, key -> new LinkedHashMap<>()).put(productId, ordered));

        forEachLine(connection, batch, """
                SELECT t.order_id, i.product_id, SUM(i.quantity)
                FROM inventory_transactions t
                         JOIN inventory_transaction_items i ON i.transaction_id = t.id
                WHERE t.order_id IN (%s) AND t.type = 'OUT' AND t.status = 'COMPLETED'
                GROUP BY t.order_id, i.product_id""".formatted(ids),
                (orderId, productId, issued) -> remaining
                        .getOrDefault(orderId, new HashMap<>())
                        .computeIfPresent(productId, (key, left) -> left > issued ? left - issued : null));
        return remaining;
    }

    private interface Line {
        void accept(long orderId, long productId, long quantity);
    }

    private static void forEachLine(Connection connection, List<OldOrder> batch, String sql, Line line)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < batch.size(); i++) {
                statement.setLong(i + 1, batch.get(i).id());
            }
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    line.accept(rows.getLong(1), rows.getLong(2), rows.getLong(3));
                }
            }
        }
    }

    private static String placeholders(int count) {
        return "?" + ",?".repeat(count - 1);
    }

    /** Quyết định trạng thái hàng của từng đơn và gom các lệnh ghi thành batch. */
    private static final class Reservations implements AutoCloseable {

        private final Connection connection;
        /** Đơn đang chờ ghi trạng thái, gom theo trạng thái để mỗi lô chỉ cần một lệnh cho mỗi loại. */
        private final Map<String, List<Long>> marked = new LinkedHashMap<>();
        private final Map<Long, Long> available;
        private final Map<Long, Long> reserved = new HashMap<>();
        private final PreparedStatement reservation;
        private final PreparedStatement movement;
        private final PreparedStatement reservedTotal;
        private int reservedOrders;
        private int rejectedOrders;
        private int ordersWithoutSlip;

        Reservations(Connection connection, Map<Long, Long> available) throws SQLException {
            this.connection = connection;
            this.available = available;
            this.reservation = connection.prepareStatement(
                    "INSERT INTO stock_reservations (order_id, product_id, quantity) VALUES (?, ?, ?)");
            this.movement = connection.prepareStatement("""
                    INSERT INTO stock_movements (product_id, type, reserved_change, source_key, order_id)
                    VALUES (?, 'RESERVE', ?, ?, ?)""");
            this.reservedTotal = connection.prepareStatement(
                    "UPDATE product_stock SET reserved = reserved + ? WHERE product_id = ?");
        }

        void settle(OldOrder order, Map<Long, Long> remaining) throws SQLException {
            if (remaining.isEmpty()) {
                mark(order, "ISSUED");
            } else if (order.delivered()) {
                // Để trống stock_status: người quản lý lập phiếu bù sau
                ordersWithoutSlip++;
            } else if (remaining.entrySet().stream()
                    .anyMatch(line -> available.getOrDefault(line.getKey(), 0L) < line.getValue())) {
                rejectedOrders++;
                mark(order, "REJECTED");
            } else {
                for (Map.Entry<Long, Long> line : remaining.entrySet()) {
                    hold(order.id(), line.getKey(), line.getValue());
                }
                reservedOrders++;
                mark(order, "RESERVED");
            }
        }

        private void hold(long orderId, long productId, long quantity) throws SQLException {
            available.merge(productId, -quantity, Long::sum);
            reserved.merge(productId, quantity, Long::sum);

            reservation.setLong(1, orderId);
            reservation.setLong(2, productId);
            reservation.setLong(3, quantity);
            reservation.addBatch();

            movement.setLong(1, productId);
            movement.setLong(2, quantity);
            movement.setString(3, "RESERVE:" + orderId + ":1:" + productId);
            movement.setLong(4, orderId);
            movement.addBatch();
        }

        private void mark(OldOrder order, String status) {
            marked.computeIfAbsent(status, key -> new ArrayList<>()).add(order.id());
        }

        void flush() throws SQLException {
            reservation.executeBatch();
            movement.executeBatch();
            for (Map.Entry<String, List<Long>> group : marked.entrySet()) {
                markOrders(group.getKey(), group.getValue());
            }
            marked.clear();
        }

        private void markOrders(String status, List<Long> ids) throws SQLException {
            String sql = "UPDATE orders SET stock_status = ?, reservation_version = ? WHERE id IN ("
                    + placeholders(ids.size()) + ")";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, status);
                // Chỉ đơn được giữ mới có lần giữ đầu tiên
                statement.setInt(2, status.equals("RESERVED") ? 1 : 0);
                for (int i = 0; i < ids.size(); i++) {
                    statement.setLong(i + 3, ids.get(i));
                }
                statement.executeUpdate();
            }
        }

        void saveReservedTotals() throws SQLException {
            for (Map.Entry<Long, Long> total : reserved.entrySet()) {
                reservedTotal.setLong(1, total.getValue());
                reservedTotal.setLong(2, total.getKey());
                reservedTotal.addBatch();
            }
            reservedTotal.executeBatch();
        }

        @Override
        public void close() throws SQLException {
            try (reservation; movement; reservedTotal) {
                // try-with-resources đóng cả ba lệnh
            }
        }
    }
}
