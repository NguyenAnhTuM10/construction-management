package com.example.construction_management.inventory.infrastructure;

import com.example.construction_management.dto.response.StockShortage;
import com.example.construction_management.exception.BusinessException;
import com.example.construction_management.exception.ErrorCode;
import com.example.construction_management.exception.InsufficientStockException;
import com.example.construction_management.inventory.application.StockLedger;
import com.example.construction_management.inventory.application.StockLine;
import com.example.construction_management.inventory.application.StockSlip;
import com.example.construction_management.shared.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Viết SQL trực tiếp thay vì qua entity: điều kiện còn đủ hàng phải nằm trong chính câu UPDATE để hai request
 * cùng lúc không thể cùng đọc một số tồn rồi cùng trừ.
 */
@Repository
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
class JdbcStockLedger implements StockLedger {

    private final JdbcClient jdbc;
    private final CurrentUser currentUser;

    @Override
    public void open(long productId) {
        jdbc.sql("INSERT INTO product_stock (product_id) VALUES (?)").param(productId).update();
    }

    @Override
    public void close(long productId) {
        boolean hasStock = jdbc.sql("""
                        SELECT on_hand > 0 OR reserved > 0 FROM product_stock WHERE product_id = ? FOR UPDATE""")
                .param(productId).query(Boolean.class).optional().orElse(false);
        if (hasStock) {
            throw new BusinessException(ErrorCode.CANNOT_DELETE_PRODUCT_WITH_STOCK);
        }
        jdbc.sql("DELETE FROM product_stock WHERE product_id = ?").param(productId).update();
    }

    @Override
    public void lock(Collection<Long> productIds) {
        // Khóa từng dòng một: một câu IN có thể quét cả bảng và khóa theo thứ tự không đoán được
        productIds.stream().sorted().distinct().forEach(productId ->
                jdbc.sql("SELECT product_id FROM product_stock WHERE product_id = ? FOR UPDATE")
                        .param(productId).query(Long.class).optional());
    }

    @Override
    public void reserve(long orderId, int version, List<StockLine> lines) {
        List<StockLine> ascending = lines.stream().sorted(Comparator.comparingLong(StockLine::productId)).toList();
        List<StockShortage> shortages = new ArrayList<>();
        for (StockLine line : ascending) {
            int updated = jdbc.sql("""
                            UPDATE product_stock SET reserved = reserved + :quantity
                            WHERE product_id = :productId AND on_hand - reserved >= :quantity""")
                    .param("quantity", line.quantity())
                    .param("productId", line.productId())
                    .update();
            if (updated == 0) {
                shortages.add(shortage(line.productId(), line.quantity(), available(line.productId())));
            }
        }
        // Chạy hết các món rồi mới báo để người dùng thấy đủ món thiếu; ném lỗi thì phần đã giữ được hoàn lại
        if (!shortages.isEmpty()) {
            throw new InsufficientStockException(shortages);
        }
        for (StockLine line : ascending) {
            jdbc.sql("INSERT INTO stock_reservations (order_id, product_id, quantity) VALUES (?, ?, ?)")
                    .params(orderId, line.productId(), line.quantity())
                    .update();
            append(new Movement(line.productId(), null, "RESERVE", 0, line.quantity(),
                    "RESERVE:" + orderId + ":" + version + ":" + line.productId(), orderId, null));
        }
    }

    @Override
    public void release(long orderId, int version) {
        // Không cần khóa dòng giữ: chỉ người đang khóa dòng đơn mới đổi được chúng
        held(orderId).forEach((productId, quantity) -> {
            requireOneRow(jdbc.sql("UPDATE product_stock SET reserved = reserved - ? WHERE product_id = ?")
                    .params(quantity, productId)
                    .update(), productId);
            append(new Movement(productId, null, "RELEASE", 0, -quantity,
                    "RELEASE:" + orderId + ":" + version + ":" + productId, orderId, null));
        });
        jdbc.sql("DELETE FROM stock_reservations WHERE order_id = ?").param(orderId).update();
    }

    @Override
    public void receive(StockSlip slip) {
        for (StockSlip.Line line : slip.lines()) {
            int updated = jdbc.sql("""
                            UPDATE product_stock SET on_hand = on_hand + :quantity
                            WHERE product_id = :productId AND on_hand <= :limit - :quantity""")
                    .param("quantity", line.quantity())
                    .param("productId", line.productId())
                    .param("limit", Integer.MAX_VALUE)
                    .update();
            if (updated == 0) {
                throw new BusinessException(ErrorCode.STOCK_LIMIT_EXCEEDED);
            }
            putIntoWarehouse(slip.warehouseId(), line);
            append(slipMovement(slip, line, "RECEIPT", line.quantity(), 0, null));
        }
    }

    @Override
    public void issueReserved(StockSlip slip, long orderId) {
        lock(productIds(slip));
        List<StockShortage> shortages = new ArrayList<>();
        for (StockSlip.Line line : slip.lines()) {
            if (!takeHeld(orderId, line)) {
                throw new BusinessException(ErrorCode.SLIP_EXCEEDS_ORDER);
            }
            if (!takeFromWarehouse(slip.warehouseId(), line)) {
                shortages.add(shortage(line.productId(), line.quantity(),
                        warehouseQuantity(slip.warehouseId(), line.productId())));
                continue;
            }
            requireOneRow(jdbc.sql("""
                            UPDATE product_stock SET on_hand = on_hand - :quantity, reserved = reserved - :quantity
                            WHERE product_id = :productId AND reserved >= :quantity""")
                    .param("quantity", line.quantity())
                    .param("productId", line.productId())
                    .update(), line.productId());
            append(slipMovement(slip, line, "ISSUE", -line.quantity(), -line.quantity(), orderId));
        }
        if (!shortages.isEmpty()) {
            throw new InsufficientStockException(shortages);
        }
        deleteEmptyReservations(orderId);
    }

    @Override
    public void issueUnreserved(StockSlip slip, Long orderId) {
        // Đã khóa dòng tồn của sản phẩm nên số của cả hai nơi đứng yên từ lúc đọc tới lúc trừ
        lock(productIds(slip));
        List<StockShortage> shortages = new ArrayList<>();
        for (StockSlip.Line line : slip.lines()) {
            int takeable = Math.min(available(line.productId()),
                    warehouseQuantity(slip.warehouseId(), line.productId()));
            if (takeable < line.quantity()) {
                shortages.add(shortage(line.productId(), line.quantity(), takeable));
                continue;
            }
            requireOneRow(jdbc.sql("""
                            UPDATE product_stock SET on_hand = on_hand - :quantity
                            WHERE product_id = :productId AND on_hand - reserved >= :quantity""")
                    .param("quantity", line.quantity())
                    .param("productId", line.productId())
                    .update(), line.productId());
            requireOneRow(takeFromWarehouse(slip.warehouseId(), line) ? 1 : 0, line.productId());
            append(slipMovement(slip, line, "ISSUE", -line.quantity(), 0, orderId));
        }
        if (!shortages.isEmpty()) {
            throw new InsufficientStockException(shortages);
        }
    }

    @Override
    public void releaseIssuedEarlier(StockSlip slip, long orderId) {
        lock(productIds(slip));
        for (StockSlip.Line line : slip.lines()) {
            if (!takeHeld(orderId, line)) {
                throw new BusinessException(ErrorCode.SLIP_EXCEEDS_ORDER);
            }
            requireOneRow(jdbc.sql("UPDATE product_stock SET reserved = reserved - ? WHERE product_id = ?")
                    .params(line.quantity(), line.productId())
                    .update(), line.productId());
            append(new Movement(line.productId(), null, "RELEASE", 0, -line.quantity(),
                    "LINK:" + slip.transactionId() + ":" + line.productId(), orderId, slip.transactionId()));
        }
        deleteEmptyReservations(orderId);
    }

    @Override
    public Map<Long, Integer> held(long orderId) {
        Map<Long, Integer> held = new LinkedHashMap<>();
        jdbc.sql("""
                        SELECT product_id, quantity FROM stock_reservations
                        WHERE order_id = ? AND quantity > 0 ORDER BY product_id""")
                .param(orderId)
                .query(row -> {
                    held.put(row.getLong("product_id"), row.getInt("quantity"));
                });
        return held;
    }

    /** Phải là Timestamp: driver mới đổi sang múi giờ của kết nối, giống cách Hibernate ghi và đọc. */
    private static Timestamp now() {
        return Timestamp.valueOf(LocalDateTime.now());
    }

    private static List<Long> productIds(StockSlip slip) {
        return slip.lines().stream().map(StockSlip.Line::productId).toList();
    }

    /** Số chưa ai giữ; sản phẩm không có dòng tồn coi như hết hàng. */
    private int available(long productId) {
        return jdbc.sql("SELECT on_hand - reserved FROM product_stock WHERE product_id = ?")
                .param(productId).query(Integer.class).optional().orElse(0);
    }

    private int warehouseQuantity(long warehouseId, long productId) {
        return jdbc.sql("SELECT quantity FROM inventory_balances WHERE warehouse_id = ? AND product_id = ?")
                .params(warehouseId, productId).query(Integer.class).optional().orElse(0);
    }

    /**
     * Cộng vào kho và tính lại giá vốn bình quân. Người gọi đã khóa dòng tồn của sản phẩm nên không ai chen vào giữa
     * hai câu lệnh. Không dùng ON DUPLICATE KEY UPDATE: câu đó khóa cả khoảng trước dòng tìm thấy, làm hai phiếu nhập
     * ở hai kho khóa chéo nhau.
     */
    private void putIntoWarehouse(long warehouseId, StockSlip.Line line) {
        // MySQL gán lần lượt từ trái sang: giá vốn phải đứng trước quantity để còn đọc được số cũ
        int updated = jdbc.sql("""
                        UPDATE inventory_balances
                        SET average_cost = ROUND((COALESCE(average_cost, 0) * quantity + :value)
                                / (quantity + :quantity), 2),
                            quantity = quantity + :quantity,
                            last_updated = :now
                        WHERE warehouse_id = :warehouseId AND product_id = :productId""")
                .param("value", line.value())
                .param("quantity", line.quantity())
                .param("now", now())
                .param("warehouseId", warehouseId)
                .param("productId", line.productId())
                .update();
        if (updated == 0) {
            jdbc.sql("""
                            INSERT INTO inventory_balances (warehouse_id, product_id, quantity, average_cost, last_updated)
                            VALUES (:warehouseId, :productId, :quantity, ROUND(:value / :quantity, 2), :now)""")
                    .param("warehouseId", warehouseId)
                    .param("productId", line.productId())
                    .param("quantity", line.quantity())
                    .param("value", line.value())
                    .param("now", now())
                    .update();
        }
    }

    /** Trừ phần đơn đang giữ; false khi vượt số còn giữ hoặc đơn không giữ món này. */
    private boolean takeHeld(long orderId, StockSlip.Line line) {
        return jdbc.sql("""
                        UPDATE stock_reservations SET quantity = quantity - :quantity
                        WHERE order_id = :orderId AND product_id = :productId AND quantity >= :quantity""")
                .param("quantity", line.quantity())
                .param("orderId", orderId)
                .param("productId", line.productId())
                .update() == 1;
    }

    private void deleteEmptyReservations(long orderId) {
        jdbc.sql("DELETE FROM stock_reservations WHERE order_id = ? AND quantity = 0").param(orderId).update();
    }

    private boolean takeFromWarehouse(long warehouseId, StockSlip.Line line) {
        return jdbc.sql("""
                        UPDATE inventory_balances SET quantity = quantity - :quantity, last_updated = :now
                        WHERE warehouse_id = :warehouseId AND product_id = :productId AND quantity >= :quantity""")
                .param("quantity", line.quantity())
                .param("now", now())
                .param("warehouseId", warehouseId)
                .param("productId", line.productId())
                .update() == 1;
    }

    private StockShortage shortage(long productId, long requested, int available) {
        return jdbc.sql("SELECT code, name FROM products WHERE id = ?")
                .param(productId)
                .query((row, number) -> new StockShortage(productId, row.getString("code"), row.getString("name"),
                        requested, available))
                .single();
    }

    /** Số tồn đã kiểm trước đó nên câu lệnh phải đổi đúng một dòng; khác đi là các bảng tồn đã lệch nhau. */
    private static void requireOneRow(int updated, long productId) {
        if (updated != 1) {
            throw new IllegalStateException("Số tồn của sản phẩm " + productId + " không khớp giữa các bảng");
        }
    }

    private static Movement slipMovement(StockSlip slip, StockSlip.Line line, String type, long onHandChange,
                                         long reservedChange, Long orderId) {
        return new Movement(line.productId(), slip.warehouseId(), type, onHandChange, reservedChange,
                "SLIP:" + slip.transactionId() + ":" + line.productId(), orderId, slip.transactionId());
    }

    private void append(Movement movement) {
        jdbc.sql("""
                        INSERT INTO stock_movements (product_id, warehouse_id, type, on_hand_change, reserved_change,
                                                     source_key, order_id, transaction_id, created_by, created_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(Arrays.asList(movement.productId(), movement.warehouseId(), movement.type(),
                        movement.onHandChange(), movement.reservedChange(), movement.sourceKey(), movement.orderId(),
                        movement.transactionId(), currentUser.username(), now()))
                .update();
    }

    /** Một dòng của stock_movements. */
    private record Movement(long productId, Long warehouseId, String type, long onHandChange, long reservedChange,
                            String sourceKey, Long orderId, Long transactionId) {
    }
}
