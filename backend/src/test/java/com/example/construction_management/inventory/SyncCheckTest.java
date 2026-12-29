package com.example.construction_management.inventory;

import com.example.construction_management.support.StockApiTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

import static org.assertj.core.api.Assertions.assertThat;

/** AC C6: không còn hai số để đồng bộ; API kiểm tra đối chiếu các nguồn và chỉ báo, không sửa. */
class SyncCheckTest extends StockApiTest {

    @Test
    void nothingIsReportedWhenEverythingAgrees() {
        long product = stocked(10);
        order(line(product, 3));

        assertThat(check()).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "product table  | UPDATE product_stock SET on_hand = on_hand + ? WHERE product_id = ?",
            "warehouses     | UPDATE inventory_balances SET quantity = quantity + ? WHERE product_id = ?",
            "reservations   | UPDATE stock_reservations SET quantity = quantity + ? WHERE product_id = ?",
            "movements      | UPDATE stock_movements SET on_hand_change = on_hand_change + ? WHERE product_id = ? AND type = 'OPENING'"})
    void aProductWhoseSourcesDisagreeIsReportedWithAllSixNumbers(String source, String tamper) {
        long product = stocked(10);
        order(line(product, 3));
        stocked(5);
        jdbc.update(tamper, 1, product);
        try {
            JsonNode found = check();

            assertThat(found).hasSize(1);
            JsonNode row = found.get(0);
            assertThat(row.path("productId").asLong()).isEqualTo(product);
            assertThat(row.path("onHand").asInt()).isEqualTo(source.equals("product table") ? 11 : 10);
            assertThat(row.path("warehouseTotal").asInt()).isEqualTo(source.equals("warehouses") ? 11 : 10);
            assertThat(row.path("movementTotal").asInt()).isEqualTo(source.equals("movements") ? 11 : 10);
            assertThat(row.path("reserved").asInt()).isEqualTo(3);
            assertThat(row.path("heldTotal").asInt()).isEqualTo(source.equals("reservations") ? 4 : 3);
            assertThat(row.path("reservedMovementTotal").asInt()).isEqualTo(3);
        } finally {
            jdbc.update(tamper, -1, product);
        }
    }

    @Test
    void theSyncActionsAreGoneAndTheTotalIsWhatLiesInTheWarehouses() {
        long product = stocked(10);
        data.stock(data.warehouse(), product, 5);
        order(line(product, 3));

        assertThat(api.post("/inventory/sync/product/" + product, admin, null).status()).isIn(404, 405);
        assertThat(api.post("/inventory/sync/all", admin, null).status()).isIn(404, 405);
        assertThat(api.get("/inventory/sync/product/" + product + "/total", admin).data().path("totalStock").asInt())
                .isEqualTo(15);
    }

    private JsonNode check() {
        var reply = api.get("/inventory/sync/check", admin);
        ok(reply);
        return reply.data();
    }
}
