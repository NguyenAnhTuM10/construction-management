package com.example.construction_management.support;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Lớp cha của test tồn kho: các lời gọi API hay dùng, và kiểm bất biến sau mỗi test. */
public abstract class StockApiTest extends ApiTest {

    protected String admin;
    protected long customer;
    protected long warehouse;
    private long category;

    /** Một dòng hàng của đơn hoặc của phiếu. */
    public record Line(long product, long quantity, Number price) {
    }

    /** Ba số của sản phẩm: trong kho, đang giữ, bán được. */
    public record Stock(int onHand, int reserved, int available) {
    }

    @BeforeEach
    void prepareStockData() {
        admin = tokenFor("ADMIN");
        customer = data.customer();
        warehouse = data.warehouse();
        category = data.category();
    }

    /** Chạy trước bước xóa dữ liệu của lớp cha. */
    @AfterEach
    void stockStaysConsistent() {
        StockInvariants.assertHolds(jdbc);
    }

    protected static Line line(long product, long quantity) {
        return new Line(product, quantity, 2000);
    }

    protected static Line line(long product, long quantity, Number price) {
        return new Line(product, quantity, price);
    }

    /** Sản phẩm mới có {@code quantity} cái (giá vốn 1000) trong kho mặc định; 0 là chưa có dòng tồn ở kho nào. */
    protected long stocked(int quantity) {
        long product = data.productWithoutStock(category);
        if (quantity > 0) {
            data.stock(warehouse, product, quantity);
        }
        return product;
    }

    protected Stock stockOf(long product) {
        return jdbc.queryForObject("SELECT on_hand, reserved FROM product_stock WHERE product_id = ?",
                (row, n) -> new Stock(row.getInt(1), row.getInt(2), row.getInt(1) - row.getInt(2)), product);
    }

    protected static Stock stock(int onHand, int reserved) {
        return new Stock(onHand, reserved, onHand - reserved);
    }

    protected int inWarehouse(long warehouseId, long product) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(quantity), 0) FROM inventory_balances"
                + " WHERE warehouse_id = ? AND product_id = ?", Integer.class, warehouseId, product);
    }

    // ---------- Đơn hàng ----------

    protected Map<String, Object> orderBody(Line... lines) {
        return Map.of("customerId", customer, "items", items("price", lines));
    }

    protected Reply placeOrder(Line... lines) {
        return api.post("/orders", admin, orderBody(lines));
    }

    protected long order(Line... lines) {
        Reply reply = placeOrder(lines);
        assertThat(reply.status()).as("%s", reply).isEqualTo(201);
        return reply.data().path("id").asLong();
    }

    protected Reply editOrder(long order, Line... lines) {
        return api.put("/orders/" + order, admin, Map.of("items", items("price", lines)));
    }

    protected Reply move(long order, String status) {
        return api.patch("/orders/" + order + "/status", admin, Map.of("status", status));
    }

    protected void moveOk(long order, String... statuses) {
        for (String status : statuses) {
            ok(move(order, status));
        }
    }

    protected long processingOrder(Line... lines) {
        long order = order(lines);
        moveOk(order, "CONFIRMED", "PROCESSING");
        return order;
    }

    protected Reply cancel(long order) {
        return api.post("/orders/" + order + "/cancel", admin, null);
    }

    protected String stockStatus(long order) {
        return text("SELECT stock_status FROM orders WHERE id = ?", order);
    }

    protected String orderStatus(long order) {
        return text("SELECT status FROM orders WHERE id = ?", order);
    }

    /** Số còn giữ của đơn theo sản phẩm; món không còn giữ thì không có trong kết quả. */
    protected Map<Long, Integer> held(long order) {
        Map<Long, Integer> held = new LinkedHashMap<>();
        jdbc.query("SELECT product_id, quantity FROM stock_reservations WHERE order_id = ? AND quantity > 0",
                row -> {
                    held.put(row.getLong(1), row.getInt(2));
                }, order);
        return held;
    }

    /** Đơn của bản cũ, một món: không giữ hàng, trạng thái hàng đặt thẳng. */
    protected long legacyOrder(long product, int quantity, String status, String stockStatus) {
        long order = data.order(customer, data.employee(), product, "CANCELLED", 4000, 0L, 4000L);
        jdbc.update("UPDATE orders SET status = ?, stock_status = ? WHERE id = ?", status, stockStatus, order);
        jdbc.update("UPDATE order_items SET quantity = ? WHERE order_id = ?", quantity, order);
        return order;
    }

    // ---------- Phiếu kho ----------

    protected Map<String, Object> slipBody(String type, String reason, Long order, long warehouseId, Line... lines) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("warehouseId", warehouseId);
        body.put("type", type);
        body.put("reason", reason);
        body.put("orderId", order);
        body.put("transactionDate", "2025-03-01T08:00:00");
        body.put("items", items("unitPrice", lines));
        return body;
    }

    protected Reply createSlip(String type, String reason, Long order, long warehouseId, Line... lines) {
        return api.post("/inventory/transactions", admin, slipBody(type, reason, order, warehouseId, lines));
    }

    protected long slip(String type, String reason, Long order, long warehouseId, Line... lines) {
        Reply reply = createSlip(type, reason, order, warehouseId, lines);
        assertThat(reply.status()).as("%s", reply).isEqualTo(201);
        return reply.data().path("id").asLong();
    }

    protected long issueSlip(long order, long warehouseId, Line... lines) {
        return slip("OUT", "SALE", order, warehouseId, lines);
    }

    protected Reply complete(long slip) {
        return api.post("/inventory/transactions/" + slip + "/complete", admin, null);
    }

    protected void issue(long order, long warehouseId, Line... lines) {
        ok(complete(issueSlip(order, warehouseId, lines)));
    }

    protected void receive(long warehouseId, Line... lines) {
        ok(complete(slip("IN", "PURCHASE", null, warehouseId, lines)));
    }

    // ---------- Kiểm phản hồi ----------

    protected static void ok(Reply reply) {
        assertThat(reply.is2xx()).as("%s", reply).isTrue();
    }

    protected static void assertError(Reply reply, int status, int code) {
        assertThat(reply.status()).as("%s", reply).isEqualTo(status);
        assertThat(reply.json().path("code").asInt()).as("%s", reply).isEqualTo(code);
    }

    /** Lỗi thiếu hàng, mỗi món dạng "productId cần còn". */
    protected static void assertShortages(Reply reply, String... expected) {
        assertError(reply, 400, 5003);
        assertThat(shortages(reply.data())).as("%s", reply).containsExactlyInAnyOrder(expected);
    }

    protected static List<String> shortages(JsonNode data) {
        List<String> found = new ArrayList<>();
        data.path("shortages").forEach(item -> found.add(item.path("productId").asLong() + " "
                + item.path("requested").asLong() + " " + item.path("available").asInt()));
        return found;
    }

    protected static String shortage(long product, long requested, int available) {
        return product + " " + requested + " " + available;
    }

    /** Việc bị từ chối không được thêm, sửa hay xóa dòng nào trong database. */
    protected Reply assertRefusedWithoutChange(int status, int code, java.util.function.Supplier<Reply> request) {
        Map<String, Long> before = DatabaseSnapshot.checksums(jdbc);
        Reply reply = request.get();
        assertError(reply, status, code);
        assertThat(DatabaseSnapshot.checksums(jdbc)).as("%s", reply).isEqualTo(before);
        return reply;
    }

    private static List<Map<String, Object>> items(String priceField, Line... lines) {
        return Arrays.stream(lines).<Map<String, Object>>map(line -> Map.of(
                "productId", line.product(), "quantity", line.quantity(), priceField, line.price())).toList();
    }
}
