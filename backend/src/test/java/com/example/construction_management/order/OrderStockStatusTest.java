package com.example.construction_management.order;

import com.example.construction_management.support.Reply;
import com.example.construction_management.support.StockApiTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;

/** AC D1, D3, D4: trạng thái hàng quyết định đơn được đi tiếp tới đâu. */
class OrderStockStatusTest extends StockApiTest {

    @ParameterizedTest
    @CsvSource(value = {"PENDING, REJECTED, CONFIRMED", "PENDING, RELEASED, CONFIRMED", "PENDING, null, CONFIRMED",
            "CONFIRMED, REJECTED, PROCESSING", "CONFIRMED, null, PROCESSING"}, nullValues = "null")
    void confirmingAndProcessingNeedHeldStock(String status, String stockStatus, String next) {
        long product = stocked(100);
        long order = orderWithoutHold(product, 5, status, stockStatus);

        assertRefusedWithoutChange(409, 5017, () -> move(order, next));
    }

    @Test
    void shippingNeedsEverythingIssued() {
        long product = stocked(100);
        long order = processingOrder(line(product, 30));

        Reply nothingIssued = assertRefusedWithoutChange(409, 5018, () -> move(order, "SHIPPING"));
        issue(order, warehouse, line(product, 29));
        assertRefusedWithoutChange(409, 5018, () -> move(order, "SHIPPING"));
        issue(order, warehouse, line(product, 1));

        assertThat(stockStatus(order)).isEqualTo("ISSUED");
        moveOk(order, "SHIPPING", "COMPLETED");
        assertThat(nothingIssued.json().path("message").asString()).containsIgnoringCase("xuất");
    }

    @Test
    void skippingAStepIsStillTheOldBusinessError() {
        long order = order(line(stocked(10), 1));

        assertRefusedWithoutChange(400, 6001, () -> move(order, "PROCESSING"));
        assertRefusedWithoutChange(400, 6001, () -> move(order, "SHIPPING"));
    }

    @Test
    void theDetailAndEveryListEndWithTheStockStatus() {
        long product = stocked(10);
        long order = order(line(product, 1));
        long employee = jdbc.queryForObject("SELECT employee_id FROM orders WHERE id = ?", Long.class, order);
        String warehouseKeeper = tokenFor("WAREHOUSE");

        for (String token : List.of(admin, warehouseKeeper)) {
            JsonNode detail = api.get("/orders/" + order, token).data();
            assertThat(detail.path("stockStatus").asString()).isEqualTo("RESERVED");
            assertThat(Reply.keys(detail)).last().isEqualTo("stockStatus");

            for (String path : List.of("/orders", "/orders/customer/" + customer, "/orders/employee/" + employee,
                    "/orders/status/PENDING",
                    "/orders/date-range?start=2000-01-01T00:00:00&end=2100-01-01T00:00:00")) {
                JsonNode found = find(api.get(path, token).data(), order);
                assertThat(found.path("stockStatus").asString()).as(path).isEqualTo("RESERVED");
                assertThat(Reply.keys(found)).as(path).last().isEqualTo("stockStatus");
            }
        }
    }

    @Test
    void aStockStatusSentByTheClientIsIgnored() {
        long product = stocked(10);
        Map<String, Object> body = new java.util.LinkedHashMap<>(orderBody(line(product, 2)));
        body.put("stockStatus", "ISSUED");
        Reply created = api.post("/orders", admin, body);
        ok(created);
        long order = created.data().path("id").asLong();

        ok(api.put("/orders/" + order, admin, Map.of("stockStatus", "ISSUED")));
        ok(api.patch("/orders/" + order + "/status", admin, Map.of("status", "CONFIRMED", "stockStatus", "ISSUED")));

        assertThat(stockStatus(order)).isEqualTo("RESERVED");
        assertThat(held(order)).isEqualTo(Map.of(product, 2));
    }

    @Test
    void aRejectedOrderShowsWhatIsMissingAndIsReservedAgainAfterGoodsArrive() {
        long product = stocked(3);
        long order = orderWithoutHold(product, 5, "CONFIRMED", "REJECTED");

        JsonNode detail = api.get("/orders/" + order, admin).data();
        assertThat(shortages(detail)).containsExactly(shortage(product, 5, 3));
        assertShortages(assertRefusedWithoutChange(400, 5003, () -> reserve(order)), shortage(product, 5, 3));

        receive(warehouse, line(product, 2));
        Reply reserved = reserve(order);

        assertThat(reserved.status()).as("%s", reserved).isEqualTo(200);
        assertThat(reserved.data().path("stockStatus").asString()).isEqualTo("RESERVED");
        assertThat(reserved.data().has("shortages")).isFalse();
        assertThat(held(order)).isEqualTo(Map.of(product, 5));
        assertThat(api.get("/orders/" + order, admin).data().has("shortages")).isFalse();
    }

    @Test
    void onlyARejectedOrderCanBeReservedAgain() {
        long order = order(line(stocked(10), 1));

        assertRefusedWithoutChange(409, 5025, () -> reserve(order));
        ok(cancel(order));
        assertRefusedWithoutChange(409, 5025, () -> reserve(order));
    }

    @Test
    void aRejectedOrderCanBeRetriedWithSmallerLinesOrCancelled() {
        long product = stocked(3);
        long edited = orderWithoutHold(product, 5, "PENDING", "REJECTED");
        long cancelled = orderWithoutHold(product, 5, "PENDING", "REJECTED");

        ok(editOrder(edited, line(product, 3)));
        ok(cancel(cancelled));

        assertThat(stockStatus(edited)).isEqualTo("RESERVED");
        assertThat(stockStatus(cancelled)).isEqualTo("RELEASED");
        assertThat(stockOf(product)).isEqualTo(stock(3, 3));
    }

    private Reply reserve(long order) {
        return api.post("/orders/" + order + "/reserve", admin, null);
    }

    /** Đơn không giữ gì, như đơn của bản cũ sau khi chuyển dữ liệu. */
    private long orderWithoutHold(long product, int quantity, String status, String stockStatus) {
        long order = data.order(customer, data.employee(), product, "CANCELLED", 4000, 0L, 4000L);
        jdbc.update("UPDATE orders SET status = ?, stock_status = ? WHERE id = ?", status, stockStatus, order);
        jdbc.update("UPDATE order_items SET quantity = ? WHERE order_id = ?", quantity, order);
        return order;
    }

    private static JsonNode find(JsonNode orders, long id) {
        return StreamSupport.stream(orders.spliterator(), false)
                .filter(order -> order.path("id").asLong() == id)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Danh sách không có đơn " + id + ": " + orders));
    }
}
