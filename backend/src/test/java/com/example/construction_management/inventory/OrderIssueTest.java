package com.example.construction_management.inventory;

import com.example.construction_management.support.Race;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.StockApiTest;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC B3: một đơn xuất bằng nhiều phiếu từ nhiều kho; đủ thì ISSUED. */
class OrderIssueTest extends StockApiTest {

    @Test
    void severalSlipsFromSeveralWarehousesIssueTheOrder() {
        long first = stocked(20);
        long second = stocked(20);
        long other = data.warehouse();
        data.stock(other, first, 20);
        long order = processingOrder(line(first, 30), line(second, 5));

        issue(order, warehouse, line(first, 20), line(second, 5));

        assertThat(stockStatus(order)).isEqualTo("RESERVED");
        assertThat(held(order)).isEqualTo(Map.of(first, 10));

        issue(order, other, line(first, 10));

        assertThat(stockStatus(order)).isEqualTo("ISSUED");
        assertThat(held(order)).isEmpty();
        assertThat(inWarehouse(warehouse, first)).isZero();
        assertThat(inWarehouse(other, first)).isEqualTo(10);
        assertThat(stockOf(first)).isEqualTo(stock(10, 0));
        assertThat(stockOf(second)).isEqualTo(stock(15, 0));
    }

    @RepeatedTest(10)
    void theLastTwoSlipsCompletedAtOnceStillIssueTheOrder() {
        long first = stocked(10);
        long second = stocked(10);
        long order = processingOrder(line(first, 4), line(second, 6));
        long one = issueSlip(order, warehouse, line(first, 4));
        long two = issueSlip(order, warehouse, line(second, 6));

        List<Reply> replies = Race.together(() -> complete(one), () -> complete(two));

        assertThat(replies).extracting(Reply::status).containsOnly(200);
        assertThat(stockStatus(order)).isEqualTo("ISSUED");
        assertThat(held(order)).isEmpty();
    }
}
