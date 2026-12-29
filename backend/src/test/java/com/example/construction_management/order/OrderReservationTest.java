package com.example.construction_management.order;

import com.example.construction_management.support.Reply;
import com.example.construction_management.support.StockApiTest;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC A1, A2, A3, A6, A9: đặt và sửa đơn là giữ hàng, hàng chưa rời kho. */
class OrderReservationTest extends StockApiTest {

    @Test
    void creatingAnOrderHoldsTheStockWithoutMovingIt() {
        long product = stocked(100);

        long order = order(line(product, 30));

        assertThat(stockOf(product)).isEqualTo(stock(100, 30));
        assertThat(inWarehouse(warehouse, product)).isEqualTo(100);
        assertThat(held(order)).isEqualTo(Map.of(product, 30));
        assertThat(stockStatus(order)).isEqualTo("RESERVED");
        JsonNode seen = api.get("/products/" + product, admin).data();
        assertThat(seen.path("stock").asInt()).isEqualTo(70);
        assertThat(seen.path("onHand").asInt()).isEqualTo(100);
        assertThat(seen.path("reserved").asInt()).isEqualTo(30);
    }

    @Test
    void anOrderShortOfSeveralProductsIsRefusedListingAllOfThemAndHoldsNothing() {
        long enough = stocked(100);
        long few = stocked(5);
        long none = stocked(0);

        Reply reply = assertRefusedWithoutChange(400, 5003,
                () -> placeOrder(line(enough, 10), line(few, 6), line(none, 1)));

        assertShortages(reply, shortage(few, 6, 5), shortage(none, 1, 0));
        reply.data().path("shortages").forEach(item -> {
            long id = item.path("productId").asLong();
            assertThat(item.path("productCode").asString())
                    .isEqualTo(text("SELECT code FROM products WHERE id = ?", id));
            assertThat(item.path("productName").asString())
                    .isEqualTo(text("SELECT name FROM products WHERE id = ?", id));
        });
    }

    @Test
    void linesOfTheSameProductAreAddedUpBeforeHolding() {
        long product = stocked(100);

        assertShortages(assertRefusedWithoutChange(400, 5003,
                () -> placeOrder(line(product, 60), line(product, 60))), shortage(product, 120, 100));

        long order = order(line(product, 50), line(product, 50));

        assertThat(held(order)).isEqualTo(Map.of(product, 100));
        assertThat(stockOf(product)).isEqualTo(stock(100, 100));
    }

    @Test
    void hugeRepeatedLinesDoNotOverflowIntoASmallNumber() {
        long product = stocked(100);

        Reply reply = assertRefusedWithoutChange(400, 5003,
                () -> placeOrder(line(product, 2_000_000_000, 1), line(product, 2_000_000_000, 1)));

        assertShortages(reply, shortage(product, 4_000_000_000L, 100));
    }

    @Test
    void editingCountsWhatTheOrderAlreadyHolds() {
        long product = stocked(100);
        long order = order(line(product, 80));

        ok(editOrder(order, line(product, 100)));

        assertThat(stockOf(product)).isEqualTo(stock(100, 100));
        assertThat(held(order)).isEqualTo(Map.of(product, 100));

        Reply refused = assertRefusedWithoutChange(400, 5003, () -> editOrder(order, line(product, 101)));

        assertShortages(refused, shortage(product, 101, 100));
    }

    @Test
    void editingToOtherProductsReleasesTheOldOnes() {
        long first = stocked(10);
        long second = stocked(10);
        long order = order(line(first, 4));

        ok(editOrder(order, line(second, 7)));

        assertThat(stockOf(first)).isEqualTo(stock(10, 0));
        assertThat(stockOf(second)).isEqualTo(stock(10, 7));
        assertThat(held(order)).isEqualTo(Map.of(second, 7));
        assertThat(stockStatus(order)).isEqualTo("RESERVED");
    }

    @Test
    void editingOnlyTheCustomerTheEmployeeOrSendingNoItemsLeavesStockAlone() {
        long product = stocked(10);
        long order = order(line(product, 4));
        long movements = count("stock_movements");

        ok(api.put("/orders/" + order, admin, Map.of("customerId", data.customer())));
        ok(api.put("/orders/" + order, admin, Map.of("employeeId", data.employee())));
        ok(api.put("/orders/" + order, admin, Map.of("items", List.of())));

        assertThat(count("stock_movements")).isEqualTo(movements);
        assertThat(held(order)).isEqualTo(Map.of(product, 4));
    }

    @Test
    void receivedStockAddsToWhatIsAvailableNotToWhatIsHeld() {
        long product = stocked(100);
        order(line(product, 80));

        receive(warehouse, line(product, 10));

        assertThat(stockOf(product)).isEqualTo(stock(110, 80));
        assertThat(api.get("/products/" + product, admin).data().path("stock").asInt()).isEqualTo(30);
    }
}
