package com.example.construction_management.inventory;

import com.example.construction_management.support.Race;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.StockApiTest;
import com.example.construction_management.support.TestData;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Phiếu "Bán hàng" của bản cũ không gắn đơn: hàng đã trừ kho từ trước, ADMIN gắn nó vào đúng đơn.
 * Dữ liệu cũ được dựng bằng SQL; số trong kho của sản phẩm là số đã trừ phiếu đó rồi.
 */
class LinkOldSlipTest extends StockApiTest {

    @Test
    void linkingReleasesTheHoldWithoutTouchingTheWarehouseAndAllowsShipping() {
        long product = stocked(90);
        long order = processingOrder(line(product, 10));
        long slip = oldSlip(line(product, 10));

        Reply linked = link(slip, order);

        assertThat(linked.status()).as("%s", linked).isEqualTo(200);
        assertThat(linked.data().path("orderId").asLong()).isEqualTo(order);
        assertThat(linked.data().path("id").asLong()).isEqualTo(slip);
        assertThat(stockOf(product)).isEqualTo(stock(90, 0));
        assertThat(inWarehouse(warehouse, product)).isEqualTo(90);
        assertThat(held(order)).isEmpty();
        assertThat(stockStatus(order)).isEqualTo("ISSUED");
        assertThat(jdbc.queryForObject("SELECT CONCAT(type, ' ', on_hand_change, ' ', reserved_change)"
                        + " FROM stock_movements WHERE source_key = ?", String.class,
                "LINK:" + slip + ":" + product)).isEqualTo("RELEASE 0 -10");
        moveOk(order, "SHIPPING");
    }

    @Test
    void aPartialLinkKeepsTheRestHeldUntilItIsIssued() {
        long product = stocked(90);
        long order = processingOrder(line(product, 10));

        ok(link(oldSlip(line(product, 4)), order));

        assertThat(held(order)).isEqualTo(Map.of(product, 6));
        assertThat(stockStatus(order)).isEqualTo("RESERVED");
        assertThat(stockOf(product)).isEqualTo(stock(90, 6));
        JsonNode item = api.get("/inventory/orders-to-issue", admin).data().get(0).path("items").get(0);
        assertThat(item.path("issued").asInt()).isEqualTo(4);
        assertThat(item.path("remaining").asInt()).isEqualTo(6);
        assertRefusedWithoutChange(409, 5021,
                () -> createSlip("OUT", "SALE", order, warehouse, line(product, 7)));

        issue(order, warehouse, line(product, 6));

        assertThat(stockStatus(order)).isEqualTo("ISSUED");
        assertThat(stockOf(product)).isEqualTo(stock(84, 0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"SHIPPING", "COMPLETED"})
    void aDeliveredOrderLeavesTheListOnceItsSlipsCoverIt(String status) {
        long product = stocked(50);
        long order = legacyOrder(product, 10, status, null);

        ok(link(oldSlip(line(product, 4)), order));
        assertThat(stockStatus(order)).isNull();
        assertThat(orderIds("deliveredWithoutSlip")).containsExactly(order);

        ok(link(oldSlip(line(product, 6)), order));

        assertThat(stockStatus(order)).isEqualTo("ISSUED");
        assertThat(orderIds("deliveredWithoutSlip")).isEmpty();
        assertThat(stockOf(product)).isEqualTo(stock(50, 0));
    }

    @Test
    void aRejectedOrderCoveredByItsOldSlipBecomesIssued() {
        long product = stocked(2);
        long order = legacyOrder(product, 10, "CONFIRMED", "REJECTED");

        ok(link(oldSlip(line(product, 10)), order));

        assertThat(stockStatus(order)).isEqualTo("ISSUED");
        assertThat(stockOf(product)).isEqualTo(stock(2, 0));
    }

    @Test
    void aPartlyCoveredRejectedOrderIsOnlyShortOfTheRest() {
        long product = stocked(2);
        long order = legacyOrder(product, 10, "CONFIRMED", "REJECTED");

        ok(link(oldSlip(line(product, 4)), order));

        assertThat(stockStatus(order)).isEqualTo("REJECTED");
        assertThat(shortages(api.get("/orders/" + order, admin).data()))
                .containsExactly(shortage(product, 6, 2));
        assertThat(shortages(reconciliation().path("ordersShortOfStock").get(0)))
                .containsExactly(shortage(product, 6, 2));

        receive(warehouse, line(product, 4));
        ok(api.post("/orders/" + order + "/reserve", admin, null));

        assertThat(held(order)).isEqualTo(Map.of(product, 6));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "goods receipt,     IN,  SALE,    COMPLETED",
            "stock adjustment,  OUT, ADJUST,  COMPLETED",
            "return,            OUT, RETURN,  COMPLETED",
            "pending slip,      OUT, SALE,    PENDING",
            "cancelled slip,    OUT, SALE,    CANCELLED"})
    void onlyACompletedSaleSlipCanBeLinked(String name, String type, String reason, String status) {
        long product = stocked(90);
        long order = processingOrder(line(product, 10));
        long slip = oldSlip(type, reason, status, 30, line(product, 4));

        assertRefusedWithoutChange(409, 5028, () -> link(slip, order));
    }

    @Test
    void aLinkedSlipOrACancelledOrderIsRefused() {
        long product = stocked(90);
        long order = processingOrder(line(product, 10));
        long second = processingOrder(line(product, 10));
        long cancelled = order(line(product, 10));
        ok(cancel(cancelled));
        long slip = oldSlip(line(product, 4));

        assertRefusedWithoutChange(409, 5028, () -> link(slip, cancelled));
        ok(link(slip, order));
        assertRefusedWithoutChange(409, 5028, () -> link(slip, order));
        assertRefusedWithoutChange(409, 5028, () -> link(slip, second));
    }

    @Test
    void aSlipWithForeignProductsOrMoreThanIsLeftIsRefused() {
        long product = stocked(90);
        long foreign = stocked(90);
        long order = processingOrder(line(product, 10));
        long tooMuch = oldSlip(line(product, 11));
        long other = oldSlip(line(product, 1), line(foreign, 1));

        assertRefusedWithoutChange(409, 5021, () -> link(tooMuch, order));
        assertRefusedWithoutChange(409, 5021, () -> link(other, order));

        issue(order, warehouse, line(product, 7));
        long afterIssue = oldSlip(line(product, 4));
        assertRefusedWithoutChange(409, 5021, () -> link(afterIssue, order));
    }

    @Test
    void unknownSlipsOrdersAndAMissingOrderIdAreRefused() {
        long product = stocked(90);
        long order = processingOrder(line(product, 10));
        long slip = oldSlip(line(product, 4));

        assertRefusedWithoutChange(404, 1013, () -> link(999999999L, order));
        assertRefusedWithoutChange(404, 1009, () -> link(slip, 999999999L));
        assertRefusedWithoutChange(400, 9999,
                () -> api.post("/inventory/transactions/" + slip + "/link-order", admin, "{}"));
        assertRefusedWithoutChange(400, 9999,
                () -> api.post("/inventory/transactions/" + slip + "/link-order", admin, "{\"orderId\":null}"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"WAREHOUSE", "SALE", "ACCOUNTANT", "USER"})
    void onlyAdminLinksSlips(String role) {
        long product = stocked(90);
        long order = processingOrder(line(product, 10));
        long slip = oldSlip(line(product, 4));
        String token = tokenFor(role);

        assertRefusedWithoutChange(403, 3002, () -> api.post("/inventory/transactions/" + slip + "/link-order",
                token, Map.of("orderId", order)));
    }

    @RepeatedTest(10)
    void oneSlipLinkedToTwoOrdersAtOnceGoesToOnlyOne() {
        long product = stocked(90);
        long first = processingOrder(line(product, 10));
        long second = processingOrder(line(product, 10));
        long slip = oldSlip(line(product, 10));

        List<Reply> replies = Race.together(() -> link(slip, first), () -> link(slip, second));

        assertThat(replies).as("%s", replies).extracting(Reply::status).containsExactlyInAnyOrder(200, 409);
        replies.stream().filter(reply -> !reply.is2xx()).forEach(reply -> assertError(reply, 409, 5028));
        assertThat(stockOf(product)).isEqualTo(stock(90, 10));
    }

    @RepeatedTest(10)
    void linkingAndIssuingTheWholeOrderAtOnceHasOneWinner() {
        long product = stocked(90);
        long order = processingOrder(line(product, 10));
        long old = oldSlip(line(product, 10));
        long fresh = issueSlip(order, warehouse, line(product, 10));

        List<Reply> replies = Race.together(() -> link(old, order), () -> complete(fresh));

        assertThat(replies).as("%s", replies).extracting(Reply::status).containsExactlyInAnyOrder(200, 409);
        boolean linked = replies.get(0).is2xx();
        assertError(replies.get(linked ? 1 : 0), 409, 5021);
        assertThat(stockStatus(order)).isEqualTo("ISSUED");
        assertThat(stockOf(product)).isEqualTo(stock(linked ? 90 : 80, 0));
    }

    @RepeatedTest(10)
    void linkingAndIssuingTheTwoHalvesAtOnceBothSucceed() {
        long product = stocked(90);
        long order = processingOrder(line(product, 10));
        long old = oldSlip(line(product, 4));
        long fresh = issueSlip(order, warehouse, line(product, 6));

        List<Reply> replies = Race.together(() -> link(old, order), () -> complete(fresh));

        assertThat(replies).as("%s", replies).extracting(Reply::status).containsOnly(200);
        assertThat(stockStatus(order)).isEqualTo("ISSUED");
        assertThat(stockOf(product)).isEqualTo(stock(84, 0));
    }

    @Test
    void reconciliationListsOnlyUnlinkedCompletedSaleSlipsOldestFirst() {
        long first = stocked(90);
        long second = stocked(90);
        // Phiếu nhập sau nhưng ngày cũ hơn phải đứng trước
        long newer = oldSlip("OUT", "SALE", "COMPLETED", 5, line(first, 1));
        long older = oldSlip("OUT", "SALE", "COMPLETED", 20, line(second, 3), line(first, 2), line(second, 4));
        oldSlip("OUT", "ADJUST", "COMPLETED", 30, line(first, 1));
        oldSlip("OUT", "RETURN", "COMPLETED", 30, line(first, 1));
        oldSlip("OUT", "SALE", "PENDING", 30, line(first, 1));
        oldSlip("OUT", "SALE", "CANCELLED", 30, line(first, 1));
        oldSlip("IN", "SALE", "COMPLETED", 30, line(first, 1));
        long order = processingOrder(line(first, 10), line(second, 10));

        JsonNode found = reconciliation();

        assertThat(Reply.keys(found)).containsExactly("ordersShortOfStock", "deliveredWithoutSlip",
                "staleReservations", "unlinkedSaleSlips");
        JsonNode slips = found.path("unlinkedSaleSlips");
        assertThat(longs(slips, "transactionId")).containsExactly(older, newer);
        JsonNode slip = slips.get(0);
        assertThat(Reply.keys(slip)).containsExactly("transactionId", "transactionCode", "warehouseName",
                "transactionDate", "items");
        assertThat(slip.path("transactionCode").asString())
                .isEqualTo(text("SELECT transaction_code FROM inventory_transactions WHERE id = ?", older));
        assertThat(slip.path("warehouseName").asString())
                .isEqualTo(text("SELECT name FROM warehouses WHERE id = ?", warehouse));
        assertThat(Reply.keys(slip.path("items").get(0)))
                .containsExactly("productId", "productCode", "productName", "unit", "quantity");
        assertThat(longs(slip.path("items"), "productId")).containsExactly(first, second);
        assertThat(longs(slip.path("items"), "quantity")).containsExactly(2L, 7L);

        ok(link(older, order));

        assertThat(longs(reconciliation().path("unlinkedSaleSlips"), "transactionId")).containsExactly(newer);
    }

    private Reply link(long slip, long order) {
        return api.post("/inventory/transactions/" + slip + "/link-order", admin, Map.of("orderId", order));
    }

    /** Phiếu bán hàng đã hoàn thành của bản cũ. */
    private long oldSlip(Line... lines) {
        return oldSlip("OUT", "SALE", "COMPLETED", 30, lines);
    }

    private long oldSlip(String type, String reason, String status, int daysAgo, Line... lines) {
        String code = TestData.unique("CU-");
        Timestamp date = Timestamp.valueOf(LocalDateTime.now().minusDays(daysAgo));
        jdbc.update("""
                INSERT INTO inventory_transactions (transaction_code, warehouse_id, type, reason, status,
                    total_amount, transaction_date, created_date)
                VALUES (?, ?, ?, ?, ?, 1000, ?, ?)""", code, warehouse, type, reason, status, date, date);
        long id = jdbc.queryForObject("SELECT id FROM inventory_transactions WHERE transaction_code = ?", Long.class,
                code);
        for (Line line : lines) {
            jdbc.update("INSERT INTO inventory_transaction_items (transaction_id, product_id, quantity, unit_price,"
                    + " subtotal) VALUES (?, ?, ?, 1000, 1000)", id, line.product(), line.quantity());
        }
        return id;
    }

    private JsonNode reconciliation() {
        Reply reply = api.get("/inventory/reconciliation", admin);
        ok(reply);
        return reply.data();
    }

    private List<Long> orderIds(String list) {
        return longs(reconciliation().path(list), "orderId");
    }

    private static List<Long> longs(JsonNode rows, String field) {
        List<Long> values = new ArrayList<>();
        rows.forEach(row -> values.add(row.path(field).asLong()));
        return values;
    }
}
