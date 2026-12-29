package com.example.construction_management.inventory.infrastructure;

import com.example.construction_management.dto.response.StockShortage;
import com.example.construction_management.enums.OrderStatus;
import com.example.construction_management.inventory.application.StockQueries;
import com.example.construction_management.inventory.application.dto.OrderToIssue;
import com.example.construction_management.inventory.application.dto.StockMismatch;
import com.example.construction_management.inventory.application.dto.StockReconciliation;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Adapter: trả lời cổng {@link StockQueries} bằng SQL.
 * Mỗi câu hỏi dùng số truy vấn cố định, không phụ thuộc số đơn.
 *
 * Ngày giờ đọc và ghi qua {@link Timestamp} giống Hibernate, để không lệch múi giờ so với màn đơn hàng.
 */
@Repository
@RequiredArgsConstructor
@Transactional(readOnly = true)
class JdbcStockQueries implements StockQueries {

    private static final int STALE_AFTER_DAYS = 7;

    /** Đơn PROCESSING đang giữ: số còn phải xuất chính là số còn giữ. */
    private static final String ORDERS_TO_ISSUE = """
            SELECT o.id AS order_id, c.name AS customer_name, o.status, o.created_date,
                   i.product_id, p.code, p.name AS product_name, p.unit,
                   SUM(i.quantity) AS ordered,
                   SUM(i.quantity) - COALESCE(r.quantity, 0) AS issued,
                   COALESCE(w.quantity, 0) AS pending,
                   ROUND(COALESCE(SUM(i.price * i.quantity) / SUM(i.quantity), MAX(i.price)), 2) AS unit_price
            FROM orders o
                     JOIN order_items i ON i.order_id = o.id
                     JOIN products p ON p.id = i.product_id
                     LEFT JOIN customers c ON c.id = o.customer_id
                     LEFT JOIN stock_reservations r ON r.order_id = o.id AND r.product_id = i.product_id
                     LEFT JOIN (SELECT t.order_id, ti.product_id, SUM(ti.quantity) AS quantity
                                FROM orders d
                                         JOIN inventory_transactions t ON t.order_id = d.id
                                         JOIN inventory_transaction_items ti ON ti.transaction_id = t.id
                                WHERE d.status = 'PROCESSING' AND d.stock_status = 'RESERVED'
                                  AND t.type = 'OUT' AND t.status = 'PENDING'
                                GROUP BY t.order_id, ti.product_id) w
                               ON w.order_id = o.id AND w.product_id = i.product_id
            WHERE o.status = 'PROCESSING' AND o.stock_status = 'RESERVED'
            GROUP BY o.id, c.name, o.status, o.created_date, i.product_id, p.code, p.name, p.unit, r.quantity, w.quantity
            ORDER BY o.created_date, o.id, i.product_id""";

    /** Đơn đã giao chưa có trạng thái hàng: số đã xuất tính từ phiếu đã hoàn thành. */
    private static final String DELIVERED_WITHOUT_SLIP = """
            SELECT o.id AS order_id, c.name AS customer_name, o.status, o.created_date,
                   i.product_id, p.code, p.name AS product_name, p.unit,
                   SUM(i.quantity) AS ordered,
                   LEAST(SUM(i.quantity), COALESCE(x.quantity, 0)) AS issued,
                   COALESCE(w.quantity, 0) AS pending,
                   ROUND(COALESCE(SUM(i.price * i.quantity) / SUM(i.quantity), MAX(i.price)), 2) AS unit_price
            FROM orders o
                     JOIN order_items i ON i.order_id = o.id
                     JOIN products p ON p.id = i.product_id
                     LEFT JOIN customers c ON c.id = o.customer_id
                     LEFT JOIN (SELECT t.order_id, ti.product_id, SUM(ti.quantity) AS quantity
                                FROM orders d
                                         JOIN inventory_transactions t ON t.order_id = d.id
                                         JOIN inventory_transaction_items ti ON ti.transaction_id = t.id
                                WHERE d.status IN ('SHIPPING', 'COMPLETED') AND d.stock_status IS NULL
                                  AND t.type = 'OUT' AND t.status = 'COMPLETED'
                                GROUP BY t.order_id, ti.product_id) x
                               ON x.order_id = o.id AND x.product_id = i.product_id
                     LEFT JOIN (SELECT t.order_id, ti.product_id, SUM(ti.quantity) AS quantity
                                FROM orders d
                                         JOIN inventory_transactions t ON t.order_id = d.id
                                         JOIN inventory_transaction_items ti ON ti.transaction_id = t.id
                                WHERE d.status IN ('SHIPPING', 'COMPLETED') AND d.stock_status IS NULL
                                  AND t.type = 'OUT' AND t.status = 'PENDING'
                                GROUP BY t.order_id, ti.product_id) w
                               ON w.order_id = o.id AND w.product_id = i.product_id
            WHERE o.status IN ('SHIPPING', 'COMPLETED') AND o.stock_status IS NULL
            GROUP BY o.id, c.name, o.status, o.created_date, i.product_id, p.code, p.name, p.unit, x.quantity, w.quantity
            ORDER BY o.created_date, o.id, i.product_id""";

    /** Đơn REJECTED cần giữ phần chưa xuất, cùng cách tính với lúc chuyển dữ liệu. */
    private static final String SHORT_ORDERS = """
            SELECT o.id AS order_id, c.name AS customer_name, o.status, o.created_date,
                   i.product_id, p.code, p.name AS product_name,
                   GREATEST(SUM(i.quantity) - COALESCE(x.quantity, 0), 0) AS requested,
                   COALESCE(s.on_hand - s.reserved, 0) AS available
            FROM orders o
                     JOIN order_items i ON i.order_id = o.id
                     JOIN products p ON p.id = i.product_id
                     LEFT JOIN customers c ON c.id = o.customer_id
                     LEFT JOIN product_stock s ON s.product_id = i.product_id
                     LEFT JOIN (SELECT t.order_id, ti.product_id, SUM(ti.quantity) AS quantity
                                FROM orders d
                                         JOIN inventory_transactions t ON t.order_id = d.id
                                         JOIN inventory_transaction_items ti ON ti.transaction_id = t.id
                                WHERE d.stock_status = 'REJECTED' AND t.type = 'OUT' AND t.status = 'COMPLETED'
                                GROUP BY t.order_id, ti.product_id) x
                               ON x.order_id = o.id AND x.product_id = i.product_id
            WHERE o.stock_status = 'REJECTED' AND o.status <> 'CANCELLED'
            GROUP BY o.id, c.name, o.status, o.created_date, i.product_id, p.code, p.name, x.quantity,
                     s.on_hand, s.reserved
            ORDER BY o.created_date, o.id, i.product_id""";

    private static final String STALE_RESERVATIONS = """
            SELECT o.id AS order_id, c.name AS customer_name, o.created_date
            FROM orders o
                     LEFT JOIN customers c ON c.id = o.customer_id
            WHERE o.status = 'PENDING' AND o.stock_status = 'RESERVED' AND o.created_date < ?
            ORDER BY o.created_date, o.id""";

    private static final String UNLINKED_SALE_SLIPS = """
            SELECT t.id AS transaction_id, t.transaction_code, w.name AS warehouse_name, t.transaction_date,
                   i.product_id, p.code, p.name AS product_name, p.unit, SUM(i.quantity) AS quantity
            FROM inventory_transactions t
                     JOIN inventory_transaction_items i ON i.transaction_id = t.id
                     JOIN products p ON p.id = i.product_id
                     JOIN warehouses w ON w.id = t.warehouse_id
            WHERE t.type = 'OUT' AND t.reason = 'SALE' AND t.status = 'COMPLETED' AND t.order_id IS NULL
            GROUP BY t.id, t.transaction_code, w.name, t.transaction_date, i.product_id, p.code, p.name, p.unit
            ORDER BY t.transaction_date, t.id, i.product_id""";

    private static final String MISMATCHES = """
            SELECT p.id AS product_id, p.code, p.name AS product_name,
                   COALESCE(s.on_hand, 0) AS on_hand,
                   COALESCE(w.quantity, 0) AS warehouse_total,
                   COALESCE(m.on_hand, 0) AS movement_total,
                   COALESCE(s.reserved, 0) AS reserved,
                   COALESCE(h.quantity, 0) AS held_total,
                   COALESCE(m.reserved, 0) AS reserved_movement_total
            FROM products p
                     LEFT JOIN product_stock s ON s.product_id = p.id
                     LEFT JOIN (SELECT product_id, SUM(quantity) AS quantity
                                FROM inventory_balances GROUP BY product_id) w ON w.product_id = p.id
                     LEFT JOIN (SELECT product_id, SUM(on_hand_change) AS on_hand, SUM(reserved_change) AS reserved
                                FROM stock_movements GROUP BY product_id) m ON m.product_id = p.id
                     LEFT JOIN (SELECT product_id, SUM(quantity) AS quantity
                                FROM stock_reservations GROUP BY product_id) h ON h.product_id = p.id
            WHERE COALESCE(s.on_hand, 0) <> COALESCE(w.quantity, 0)
               OR COALESCE(s.on_hand, 0) <> COALESCE(m.on_hand, 0)
               OR COALESCE(s.reserved, 0) <> COALESCE(h.quantity, 0)
               OR COALESCE(s.reserved, 0) <> COALESCE(m.reserved, 0)
            ORDER BY p.id""";

    private final JdbcClient jdbc;

    @Override
    public List<OrderToIssue> ordersToIssue() {
        return orderLines(ORDERS_TO_ISSUE);
    }

    @Override
    public StockReconciliation reconciliation() {
        List<OrderToIssue> withoutSlip = orderLines(DELIVERED_WITHOUT_SLIP).stream()
                .filter(order -> order.items().stream().anyMatch(item -> item.remaining() > 0))
                .toList();
        return new StockReconciliation(shortOrders(), withoutSlip, staleReservations(), unlinkedSaleSlips());
    }

    @Override
    public List<StockMismatch> mismatches() {
        return jdbc.sql(MISMATCHES)
                .query((row, number) -> new StockMismatch(row.getLong("product_id"), row.getString("code"),
                        row.getString("product_name"), row.getLong("on_hand"), row.getLong("warehouse_total"),
                        row.getLong("movement_total"), row.getLong("reserved"), row.getLong("held_total"),
                        row.getLong("reserved_movement_total")))
                .list();
    }

    private List<OrderToIssue> orderLines(String sql) {
        return groupByOrder(sql, (row, number) -> {
            long ordered = row.getLong("ordered");
            long issued = row.getLong("issued");
            return new OrderToIssue.Item(row.getLong("product_id"), row.getString("code"),
                    row.getString("product_name"), row.getString("unit"), ordered, issued, ordered - issued,
                    row.getLong("pending"), row.getBigDecimal("unit_price"));
        }, order -> new OrderToIssue(order.id(), order.customerName(), order.status(), order.createdDate(),
                order.lines()));
    }

    private List<StockReconciliation.ShortOrder> shortOrders() {
        return groupByOrder(SHORT_ORDERS,
                (row, number) -> new StockShortage(row.getLong("product_id"), row.getString("code"),
                        row.getString("product_name"), row.getLong("requested"), row.getInt("available")),
                order -> new StockReconciliation.ShortOrder(order.id(), order.customerName(), order.status(),
                        order.createdDate(),
                        order.lines().stream().filter(line -> line.requested() > line.available()).toList()));
    }

    private List<StockReconciliation.StaleReservation> staleReservations() {
        LocalDateTime now = LocalDateTime.now();
        return jdbc.sql(STALE_RESERVATIONS)
                .param(Timestamp.valueOf(now.minusDays(STALE_AFTER_DAYS)))
                .query((row, number) -> {
                    LocalDateTime createdDate = createdDate(row);
                    return new StockReconciliation.StaleReservation(row.getLong("order_id"),
                            row.getString("customer_name"), createdDate,
                            Duration.between(createdDate, now).toDays());
                })
                .list();
    }

    private List<StockReconciliation.UnlinkedSlip> unlinkedSaleSlips() {
        Map<Long, StockReconciliation.UnlinkedSlip> slips = new LinkedHashMap<>();
        jdbc.sql(UNLINKED_SALE_SLIPS).query(row -> {
            long id = row.getLong("transaction_id");
            if (!slips.containsKey(id)) {
                slips.put(id, new StockReconciliation.UnlinkedSlip(id, row.getString("transaction_code"),
                        row.getString("warehouse_name"),
                        row.getTimestamp("transaction_date").toLocalDateTime(), new ArrayList<>()));
            }
            slips.get(id).items().add(new StockReconciliation.SlipItem(row.getLong("product_id"),
                    row.getString("code"), row.getString("product_name"), row.getString("unit"),
                    row.getLong("quantity")));
        });
        return List.copyOf(slips.values());
    }

    private record Order<T>(long id, String customerName, OrderStatus status, LocalDateTime createdDate,
                            List<T> lines) {
    }

    /** Gộp các dòng liền nhau của cùng một đơn, giữ thứ tự của câu truy vấn. */
    private <T, R> List<R> groupByOrder(String sql, RowMapper<T> line, Function<Order<T>, R> result) {
        Map<Long, Order<T>> orders = new LinkedHashMap<>();
        jdbc.sql(sql).query(row -> {
            long id = row.getLong("order_id");
            Order<T> order = orders.get(id);
            if (order == null) {
                order = new Order<>(id, row.getString("customer_name"), OrderStatus.valueOf(row.getString("status")),
                        createdDate(row), new ArrayList<>());
                orders.put(id, order);
            }
            order.lines().add(line.mapRow(row, 0));
        });
        return orders.values().stream().map(result).toList();
    }

    private static LocalDateTime createdDate(ResultSet row) throws SQLException {
        return row.getTimestamp("created_date").toLocalDateTime();
    }
}
