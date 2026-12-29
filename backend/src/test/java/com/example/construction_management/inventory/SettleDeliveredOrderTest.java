package com.example.construction_management.inventory;

import com.example.construction_management.support.DatabaseSnapshot;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.StockApiTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Đã kiểm kê lại kho: đơn đã giao thiếu phiếu được đánh dấu đã xuất mà không đổi số nào. */
class SettleDeliveredOrderTest extends StockApiTest {

    @ParameterizedTest
    @ValueSource(strings = {"SHIPPING", "COMPLETED"})
    void settlingMarksTheOrderIssuedAndChangesNoNumber(String status) {
        long product = stocked(10);
        long order = legacyOrder(product, 5, status, null);
        long other = legacyOrder(product, 2, status, null);
        Map<String, Long> before = DatabaseSnapshot.checksums(jdbc);

        Reply reply = settle(order);

        assertThat(reply.status()).as("%s", reply).isEqualTo(200);
        assertThat(reply.data().isMissingNode() || reply.data().isNull()).as("%s", reply).isTrue();
        Map<String, Long> after = DatabaseSnapshot.checksums(jdbc);
        after.remove("orders");
        before.remove("orders");
        assertThat(after).isEqualTo(before);
        assertThat(stockStatus(order)).isEqualTo("ISSUED");
        assertThat(orderStatus(order)).isEqualTo(status);
        assertThat(deliveredWithoutSlip()).containsExactly(other);
        assertRefusedWithoutChange(409, 5029, () -> settle(order));
    }

    @ParameterizedTest
    @CsvSource(value = {"PENDING, RESERVED", "CONFIRMED, REJECTED", "CANCELLED, RELEASED", "SHIPPING, ISSUED",
            "PROCESSING, null"}, nullValues = "null")
    void onlyADeliveredOrderWithoutASlipCanBeSettled(String status, String stockStatus) {
        long product = stocked(10);
        long order = legacyOrder(product, 5, status, stockStatus);
        if ("RESERVED".equals(stockStatus)) {
            // Đơn đang giữ thật thì tạo qua API, để bất biến về lượt giữ vẫn đúng
            jdbc.update("UPDATE orders SET stock_status = 'RELEASED', status = 'CANCELLED' WHERE id = ?", order);
            order = order(line(product, 5));
        }
        long refused = order;

        assertRefusedWithoutChange(409, 5029, () -> settle(refused));
    }

    @Test
    void anUnknownOrderIsNotFound() {
        assertRefusedWithoutChange(404, 1009, () -> settle(999999999L));
    }

    @ParameterizedTest
    @ValueSource(strings = {"WAREHOUSE", "SALE", "ACCOUNTANT", "USER"})
    void onlyAdminSettles(String role) {
        long order = legacyOrder(stocked(10), 5, "SHIPPING", null);
        String token = tokenFor(role);

        assertRefusedWithoutChange(403, 3002,
                () -> api.post("/inventory/reconciliation/orders/" + order + "/settle", token, null));
    }

    private Reply settle(long order) {
        return api.post("/inventory/reconciliation/orders/" + order + "/settle", admin, null);
    }

    private List<Long> deliveredWithoutSlip() {
        List<Long> ids = new ArrayList<>();
        api.get("/inventory/reconciliation", admin).data().path("deliveredWithoutSlip")
                .forEach(row -> ids.add(row.path("orderId").asLong()));
        return ids;
    }
}
