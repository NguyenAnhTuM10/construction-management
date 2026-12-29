package com.example.construction_management.inventory;

import com.example.construction_management.support.Reply;
import com.example.construction_management.support.StockApiTest;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC E4, E6 và hợp đồng của hai màn kho: đơn chờ xuất, đối chiếu, phiếu bù cho đơn cũ đã giao. */
class StockDeskTest extends StockApiTest {

    @Test
    void ordersToIssueListsProcessingReservedOrdersOldestFirstWithOneLinePerProduct() {
        long first = stocked(100);
        long second = stocked(100);
        long newer = processingOrder(line(first, 1));
        long older = processingOrder(line(second, 30, 200), line(first, 5), line(second, 10, 100));
        jdbc.update("UPDATE orders SET created_date = ? WHERE id = ?", daysAgo(3), older);
        issue(older, warehouse, line(first, 5), line(second, 15));
        order(line(first, 1));
        long issued = processingOrder(line(first, 2));
        issue(issued, warehouse, line(first, 2));

        JsonNode found = get("/inventory/orders-to-issue");

        assertThat(ids(found)).containsExactly(older, newer);
        JsonNode order = found.get(0);
        assertThat(Reply.keys(order)).containsExactly("orderId", "customerName", "status", "createdDate", "items");
        assertThat(order.path("status").asString()).isEqualTo("PROCESSING");
        JsonNode items = order.path("items");
        assertThat(items).hasSize(2);
        assertThat(Reply.keys(items.get(0))).containsExactly("productId", "productCode", "productName", "unit",
                "ordered", "issued", "remaining", "pending", "unitPrice");
        assertThat(progress(items.get(0))).isEqualTo(first + " 5 5 0");
        assertThat(progress(items.get(1))).isEqualTo(second + " 40 15 25");
        // (30 * 200 + 10 * 100) / 40
        assertThat(items.get(1).path("unitPrice").asDouble()).isEqualTo(175.0);
    }

    /** Phiếu đã lập mà chưa hoàn thành phải thấy được, để thủ kho không lập trùng. */
    @Test
    void slipsNotYetCompletedAreShownAsPendingAndStillCountAsRemaining() {
        long product = stocked(100);
        long order = processingOrder(line(product, 30));
        issue(order, warehouse, line(product, 5));
        issueSlip(order, warehouse, line(product, 10));
        long cancelled = issueSlip(order, warehouse, line(product, 7));
        ok(api.post("/inventory/transactions/" + cancelled + "/cancel", admin, null));

        JsonNode item = get("/inventory/orders-to-issue").get(0).path("items").get(0);

        assertThat(progress(item)).isEqualTo(product + " 30 5 25");
        assertThat(item.path("pending").asLong()).isEqualTo(10);
    }

    /** Đơn của bản cũ đã xuất 3 trên 5 rồi mới thiếu hàng: chỉ còn phải giữ 2. */
    @Test
    void reservingAnOldOrderThatWasPartlyIssuedHoldsOnlyTheRest() {
        long product = stocked(1);
        long order = legacyOrder(product, 5, "PROCESSING", "REJECTED");
        long oldSlip = data.transaction(warehouse, product, null, null);
        jdbc.update("UPDATE inventory_transactions SET type = 'OUT', reason = 'SALE', status = 'COMPLETED',"
                + " order_id = ? WHERE id = ?", order, oldSlip);
        jdbc.update("UPDATE inventory_transaction_items SET quantity = 3 WHERE transaction_id = ?", oldSlip);

        assertThat(shortages(get("/orders/" + order))).containsExactly(shortage(product, 2, 1));
        assertThat(shortages(get("/inventory/reconciliation").path("ordersShortOfStock").get(0)))
                .containsExactly(shortage(product, 2, 1));

        receive(warehouse, line(product, 1));
        ok(api.post("/orders/" + order + "/reserve", admin, null));
        assertThat(held(order)).isEqualTo(Map.of(product, 2));

        issue(order, warehouse, line(product, 2));
        assertThat(stockStatus(order)).isEqualTo("ISSUED");
        assertThat(stockOf(product)).isEqualTo(stock(0, 0));
    }

    @Test
    void reconciliationListsShortOrdersDeliveredOrdersWithoutSlipsAndOldHolds() {
        long scarce = stocked(2);
        long plenty = stocked(100);
        long rejected = legacyOrder(scarce, 5, "CONFIRMED", "REJECTED");
        long rejectedAndCancelled = legacyOrder(scarce, 5, "CANCELLED", "REJECTED");
        long delivered = legacyOrder(plenty, 3, "COMPLETED", null);
        long shipping = legacyOrder(plenty, 4, "SHIPPING", null);
        long stale = order(line(plenty, 1));
        long fresh = order(line(plenty, 1));
        long staleButConfirmed = order(line(plenty, 1));
        moveOk(staleButConfirmed, "CONFIRMED");
        jdbc.update("UPDATE orders SET created_date = ? WHERE id IN (?, ?)",
                daysAgo(10), stale, staleButConfirmed);
        jdbc.update("UPDATE orders SET created_date = ? WHERE id = ?", daysAgo(6), fresh);

        JsonNode found = get("/inventory/reconciliation");

        assertThat(ids(found.path("ordersShortOfStock"))).containsExactly(rejected)
                .doesNotContain(rejectedAndCancelled);
        assertThat(shortages(found.path("ordersShortOfStock").get(0))).containsExactly(shortage(scarce, 5, 2));
        assertThat(ids(found.path("deliveredWithoutSlip"))).containsExactlyInAnyOrder(delivered, shipping);
        assertThat(ids(found.path("staleReservations"))).containsExactly(stale);
        assertThat(found.path("staleReservations").get(0).path("heldDays").asLong()).isEqualTo(10);
    }

    @Test
    void aCompensationSlipTakesUnheldGoodsAndTakesTheOrderOffTheList() {
        long product = stocked(10);
        long held = order(line(product, 6));
        long delivered = legacyOrder(product, 5, "SHIPPING", null);

        long tooMuchForNow = issueSlip(delivered, warehouse, line(product, 5));
        assertShortages(assertRefusedWithoutChange(400, 5003, () -> complete(tooMuchForNow)),
                shortage(product, 5, 4));
        assertRefusedWithoutChange(409, 5021,
                () -> createSlip("OUT", "SALE", delivered, warehouse, line(product, 6)));

        issue(delivered, warehouse, line(product, 4));
        assertThat(stockStatus(delivered)).isNull();
        assertThat(ids(get("/inventory/reconciliation").path("deliveredWithoutSlip"))).containsExactly(delivered);

        receive(warehouse, line(product, 1));
        issue(delivered, warehouse, line(product, 1));

        assertThat(stockStatus(delivered)).isEqualTo("ISSUED");
        assertThat(ids(get("/inventory/reconciliation").path("deliveredWithoutSlip"))).isEmpty();
        assertThat(stockOf(product)).isEqualTo(stock(6, 6));
        assertThat(held(held)).containsEntry(product, 6);
    }

    @Test
    void anOldDeliveredOrderCanStillBeCompletedWithoutASlip() {
        long order = legacyOrder(stocked(10), 5, "SHIPPING", null);

        ok(move(order, "COMPLETED"));

        assertThat(stockStatus(order)).isNull();
        assertThat(api.get("/orders/" + order, admin).data().path("stockStatus").isNull()).isTrue();
    }

    /** Kết nối đổi giờ sang UTC như Hibernate chỉ khi tham số là Timestamp. */
    private static Timestamp daysAgo(int days) {
        return Timestamp.valueOf(LocalDateTime.now().minusDays(days));
    }

    /** Đơn của bản cũ: không giữ hàng. */
    private long legacyOrder(long product, int quantity, String status, String stockStatus) {
        long order = data.order(customer, data.employee(), product, "CANCELLED", 4000, 0L, 4000L);
        jdbc.update("UPDATE orders SET status = ?, stock_status = ? WHERE id = ?", status, stockStatus, order);
        jdbc.update("UPDATE order_items SET quantity = ? WHERE order_id = ?", quantity, order);
        return order;
    }

    private JsonNode get(String path) {
        Reply reply = api.get(path, admin);
        ok(reply);
        return reply.data();
    }

    private static List<Long> ids(JsonNode rows) {
        List<Long> ids = new ArrayList<>();
        rows.forEach(row -> ids.add(row.path("orderId").asLong()));
        return ids;
    }

    private static String progress(JsonNode item) {
        return item.path("productId").asLong() + " " + item.path("ordered").asLong() + " "
                + item.path("issued").asLong() + " " + item.path("remaining").asLong();
    }
}
