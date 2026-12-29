package com.example.construction_management.order;

import com.example.construction_management.support.Reply;
import com.example.construction_management.support.StockApiTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC A7, D2, AC-1.10: hủy bằng đường nào cũng bỏ giữ đúng một lần, và chỉ hủy được khi chưa xử lý, chưa xuất. */
class OrderCancellationTest extends StockApiTest {

    @ParameterizedTest
    @CsvSource({"cancel, PENDING", "cancel, CONFIRMED", "status, PENDING", "status, CONFIRMED"})
    void cancellingByEitherApiReleasesTheHoldExactlyOnce(String path, String from) {
        long product = stocked(100);
        long order = order(line(product, 30));
        order(line(product, 40));
        if (from.equals("CONFIRMED")) {
            moveOk(order, "CONFIRMED");
        }

        ok(cancelBy(path, order));

        assertThat(orderStatus(order)).isEqualTo("CANCELLED");
        assertThat(stockStatus(order)).isEqualTo("RELEASED");
        assertThat(held(order)).isEmpty();
        assertThat(stockOf(product)).isEqualTo(stock(100, 40));
        assertRefusedWithoutChange(400, 6001, () -> cancel(order));
        assertRefusedWithoutChange(400, 6001, () -> move(order, "CANCELLED"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"PROCESSING", "SHIPPING", "COMPLETED"})
    void anOrderPastConfirmationCannotBeCancelled(String status) {
        long product = stocked(100);
        long order = processingOrder(line(product, 30));
        if (!status.equals("PROCESSING")) {
            issue(order, warehouse, line(product, 30));
            moveOk(order, "SHIPPING");
        }
        if (status.equals("COMPLETED")) {
            moveOk(order, "COMPLETED");
        }

        assertRefusedWithoutChange(400, 6001, () -> cancel(order));
        assertRefusedWithoutChange(400, 6001, () -> move(order, "CANCELLED"));
    }

    /** Trạng thái này chỉ có ở dữ liệu cũ: đơn lùi về CONFIRMED hay PENDING mà kho đã xuất một phần. */
    @Test
    void aPartlyIssuedOrderCanNeitherBeCancelledNorHaveItsLinesEdited() {
        long product = stocked(100);
        long order = processingOrder(line(product, 30));
        issue(order, warehouse, line(product, 10));

        jdbc.update("UPDATE orders SET status = 'CONFIRMED' WHERE id = ?", order);
        assertRefusedWithoutChange(409, 5019, () -> cancel(order));
        assertRefusedWithoutChange(409, 5019, () -> move(order, "CANCELLED"));

        jdbc.update("UPDATE orders SET status = 'PENDING' WHERE id = ?", order);
        assertRefusedWithoutChange(409, 5019, () -> editOrder(order, line(product, 20)));
        ok(api.put("/orders/" + order, admin, Map.of("customerId", data.customer())));
        assertThat(held(order)).isEqualTo(Map.of(product, 20));
    }

    private Reply cancelBy(String path, long order) {
        return path.equals("cancel") ? cancel(order) : move(order, "CANCELLED");
    }
}
