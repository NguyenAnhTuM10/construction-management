package com.example.construction_management.order;

import com.example.construction_management.support.Reply;
import com.example.construction_management.support.StockApiTest;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC G3 (AC-1.18) qua API: nhập, đặt, xác nhận, xử lý, xuất, giao, thu tiền, báo cáo khớp. */
class EndToEndStockFlowTest extends StockApiTest {

    @Test
    void theWholeFlowEndsWithMatchingStockMoneyAndReports() {
        long product = stocked(0);
        long other = data.warehouse();
        receive(warehouse, line(product, 6, 1000));
        receive(other, line(product, 10, 1000));

        long order = order(line(product, 10, 2000));
        moveOk(order, "CONFIRMED", "PROCESSING");
        issue(order, warehouse, line(product, 6));
        issue(order, other, line(product, 4));
        moveOk(order, "SHIPPING", "COMPLETED");
        ok(api.post("/payments", admin, Map.of("orderId", order, "amount", 15000,
                "paymentDate", "2026-12-29T08:00:00", "paymentMethod", "CASH")));

        assertThat(stockOf(product)).isEqualTo(stock(6, 0));
        assertThat(inWarehouse(other, product)).isEqualTo(6);
        JsonNode seen = api.get("/orders/" + order, admin).data();
        assertThat(seen.path("stockStatus").asString()).isEqualTo("ISSUED");
        assertThat(seen.path("paidAmount").asDouble()).isEqualTo(15000);
        assertThat(seen.path("remainingDebt").asDouble()).isEqualTo(5000);

        LocalDateTime now = LocalDateTime.now();
        Reply revenue = api.get("/reports/revenue/by-customer?year=" + now.getYear() + "&month="
                + now.getMonthValue(), admin);
        ok(revenue);
        assertThat(revenue.data()).hasSize(1);
        assertThat(revenue.data().get(0).path("customerId").asLong()).isEqualTo(customer);
        assertThat(revenue.data().get(0).path("totalRevenue").asDouble()).isEqualTo(20000);
    }
}
