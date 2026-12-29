package com.example.construction_management.inventory;

import com.example.construction_management.support.Reply;
import com.example.construction_management.support.StockApiTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC B1, B2, B6, B7, B9 và bảng lỗi phiếu kho trong hợp đồng: phiếu bị từ chối không đổi gì, kể cả số mã phiếu. */
class StockSlipRulesTest extends StockApiTest {

    @Test
    void issuingForAnOrderLowersOnHandAndHoldTogether() {
        long product = stocked(100);
        long order = processingOrder(line(product, 30));

        issue(order, warehouse, line(product, 30));

        assertThat(stockOf(product)).isEqualTo(stock(70, 0));
        assertThat(inWarehouse(warehouse, product)).isEqualTo(70);
        assertThat(held(order)).isEmpty();
        assertThat(stockStatus(order)).isEqualTo("ISSUED");
        assertThat(orderStatus(order)).isEqualTo("PROCESSING");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "receipt with an order,          IN,  PURCHASE, true,  400, 5023",
            "sale without an order,          OUT, SALE,     false, 400, 5022"})
    void aSlipOfTheWrongShapeIsRefused(String name, String type, String reason, boolean withOrder, int status,
                                       int code) {
        long product = stocked(100);
        Long order = withOrder ? processingOrder(line(product, 10)) : null;

        assertRefusedWithoutChange(status, code,
                () -> createSlip(type, reason, order, warehouse, line(product, 1)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"PENDING", "CONFIRMED", "CANCELLED", "SHIPPING", "COMPLETED"})
    void aSlipForAnOrderThatIsNotBeingProcessedIsRefusedAtCreation(String status) {
        long product = stocked(100);
        long order = order(line(product, 10));
        switch (status) {
            case "CONFIRMED" -> moveOk(order, "CONFIRMED");
            case "CANCELLED" -> ok(cancel(order));
            case "SHIPPING", "COMPLETED" -> {
                moveOk(order, "CONFIRMED", "PROCESSING");
                issue(order, warehouse, line(product, 10));
                moveOk(order, "SHIPPING");
                if (status.equals("COMPLETED")) {
                    moveOk(order, "COMPLETED");
                }
            }
            default -> {
            }
        }

        assertRefusedWithoutChange(409, 5020,
                () -> createSlip("OUT", "SALE", order, warehouse, line(product, 1)));
    }

    @Test
    void theOrderIsCheckedAgainWhenTheSlipIsCompleted() {
        long product = stocked(100);
        long order = processingOrder(line(product, 10));
        long slip = issueSlip(order, warehouse, line(product, 10));
        jdbc.update("UPDATE orders SET status = 'CONFIRMED' WHERE id = ?", order);

        assertRefusedWithoutChange(409, 5020, () -> complete(slip));
    }

    @Test
    void aSlipMayNotExceedTheRemainderOrHoldForeignProducts() {
        long product = stocked(100);
        long foreign = stocked(100);
        long order = processingOrder(line(product, 30));

        assertRefusedWithoutChange(409, 5021,
                () -> createSlip("OUT", "SALE", order, warehouse, line(product, 31)));
        assertRefusedWithoutChange(409, 5021,
                () -> createSlip("OUT", "SALE", order, warehouse, line(product, 20), line(product, 11)));
        assertRefusedWithoutChange(409, 5021,
                () -> createSlip("OUT", "SALE", order, warehouse, line(foreign, 1)));
        assertRefusedWithoutChange(409, 5021,
                () -> createSlip("OUT", "SALE", order, warehouse, line(product, 1), line(foreign, 1)));
    }

    @Test
    void theRemainderIsCheckedAgainWhenTheSlipIsCompleted() {
        long product = stocked(100);
        long order = processingOrder(line(product, 30));
        long first = issueSlip(order, warehouse, line(product, 20));
        long second = issueSlip(order, warehouse, line(product, 20));
        ok(complete(first));

        assertRefusedWithoutChange(409, 5021, () -> complete(second));
    }

    @Test
    void theChosenWarehouseMustHaveEnoughEvenWhenTheTotalDoes() {
        long product = stocked(10);
        data.stock(data.warehouse(), product, 90);
        long order = processingOrder(line(product, 30));
        long slip = issueSlip(order, warehouse, line(product, 30));

        assertShortages(assertRefusedWithoutChange(400, 5003, () -> complete(slip)), shortage(product, 30, 10));
        assertThat(text("SELECT status FROM inventory_transactions WHERE id = ?", slip)).isEqualTo("PENDING");
    }

    @Test
    void aFailingSecondLineUndoesTheFirstAndLeavesTheSlipPending() {
        long first = stocked(10);
        long second = stocked(1);
        data.stock(data.warehouse(), second, 10);
        long order = processingOrder(line(first, 3), line(second, 2));
        long slip = issueSlip(order, warehouse, line(first, 3), line(second, 2));

        assertShortages(assertRefusedWithoutChange(400, 5003, () -> complete(slip)), shortage(second, 2, 1));
        assertThat(held(order)).isEqualTo(Map.of(first, 3, second, 2));
        assertThat(text("SELECT status FROM inventory_transactions WHERE id = ?", slip)).isEqualTo("PENDING");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADJUST", "RETURN", "PURCHASE"})
    void aSlipWithoutAnOrderOnlyTakesWhatNobodyHolds(String reason) {
        long product = stocked(100);
        order(line(product, 80));
        long tooMuch = slip("OUT", reason, null, warehouse, line(product, 21));

        assertShortages(assertRefusedWithoutChange(400, 5003, () -> complete(tooMuch)), shortage(product, 21, 20));
        ok(complete(slip("OUT", reason, null, warehouse, line(product, 20))));

        assertThat(stockOf(product)).isEqualTo(stock(80, 80));
    }

    @Test
    void aFinishedSlipCannotBeFinishedAgainCancelledOrDeleted() {
        long product = stocked(100);
        long done = slip("OUT", "ADJUST", null, warehouse, line(product, 1));
        ok(complete(done));
        long cancelled = slip("OUT", "ADJUST", null, warehouse, line(product, 1));
        ok(cancelSlip(cancelled));

        assertRefusedWithoutChange(400, 7002, () -> complete(done));
        assertRefusedWithoutChange(400, 7005, () -> cancelSlip(done));
        assertRefusedWithoutChange(400, 7006, () -> api.delete("/inventory/transactions/" + done, admin));
        assertRefusedWithoutChange(400, 7004, () -> complete(cancelled));
        assertRefusedWithoutChange(400, 7003, () -> cancelSlip(cancelled));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADJUST", "RETURN", "PURCHASE"})
    void onlyASaleSlipMayBelongToAnOrder(String reason) {
        long product = stocked(100);
        long order = processingOrder(line(product, 10));

        assertRefusedWithoutChange(400, 5027,
                () -> createSlip("OUT", reason, order, warehouse, line(product, 1)));

        long slip = issueSlip(order, warehouse, line(product, 1));
        jdbc.update("UPDATE inventory_transactions SET reason = ? WHERE id = ?", reason, slip);
        assertRefusedWithoutChange(400, 5027, () -> complete(slip));
    }

    @Test
    void aNullLineInASlipIsAValidationError() {
        long product = stocked(10);
        java.util.Map<String, Object> body = slipBody("OUT", "ADJUST", null, warehouse);
        java.util.List<Object> items = new java.util.ArrayList<>();
        items.add(java.util.Map.of("productId", product, "quantity", 1, "unitPrice", 1));
        items.add(null);
        body.put("items", items);

        assertRefusedWithoutChange(400, 9999, () -> api.post("/inventory/transactions", admin, body));
    }

    @Test
    void theSlipListsEndWithTheOrderId() {
        long product = stocked(100);
        long order = processingOrder(line(product, 10));
        long forOrder = issueSlip(order, warehouse, line(product, 1));
        long free = slip("OUT", "ADJUST", null, warehouse, line(product, 1));

        for (String path : java.util.List.of("/inventory/transactions",
                "/inventory/transactions/warehouse/" + warehouse, "/inventory/transactions/type/OUT",
                "/inventory/transactions/status/PENDING",
                "/inventory/transactions/date-range?start=2000-01-01T00:00:00&end=2100-01-01T00:00:00")) {
            tools.jackson.databind.JsonNode rows = api.get(path, admin).data();
            java.util.Map<Long, tools.jackson.databind.JsonNode> byId = new java.util.HashMap<>();
            rows.forEach(row -> byId.put(row.path("id").asLong(), row));
            assertThat(Reply.keys(byId.get(forOrder))).as(path).last().isEqualTo("orderId");
            assertThat(byId.get(forOrder).path("orderId").asLong()).as(path).isEqualTo(order);
            assertThat(byId.get(free).path("orderId").isNull()).as(path).isTrue();
        }
    }

    @Test
    void aFailedCreationDoesNotUseUpASlipNumber() {
        long product = stocked(100);
        String first = createSlip("OUT", "ADJUST", null, warehouse, line(product, 1))
                .data().path("transactionCode").asString();

        assertUnknownProduct(createSlip("OUT", "ADJUST", null, warehouse, line(product, 1), line(999999999L, 1)));
        String next = createSlip("OUT", "ADJUST", null, warehouse, line(product, 1))
                .data().path("transactionCode").asString();

        assertThat(number(next)).isEqualTo(number(first) + 1);
    }

    private Reply cancelSlip(long slip) {
        return api.post("/inventory/transactions/" + slip + "/cancel", admin, null);
    }

    private static void assertUnknownProduct(Reply reply) {
        assertError(reply, 404, 1008);
    }

    private static long number(String code) {
        return Long.parseLong(code.substring(2));
    }
}
