package com.example.construction_management.order;

import com.example.construction_management.support.Reply;
import com.example.construction_management.support.StockApiTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Đầu vào vượt giới hạn hoặc sai dạng bị từ chối rõ ràng: không lưu đơn, không giữ gì, không lỗi 500. */
class OrderInputLimitTest extends StockApiTest {

    private static final BigDecimal LIMIT = new BigDecimal("9999999999.99");

    @Test
    void theLargestStorableAmountIsStillAccepted() {
        long product = stocked(10);

        long order = order(line(product, 1, LIMIT));

        assertThat(jdbc.queryForObject("SELECT total FROM orders WHERE id = ?", BigDecimal.class, order))
                .isEqualByComparingTo(LIMIT);
    }

    @Test
    void aLineOrATotalPastTheMoneyLimitIsRefused() {
        long first = stocked(200_000);
        long second = stocked(10);
        BigDecimal sixBillion = new BigDecimal("6000000000");

        assertRefusedWithoutChange(400, 5026, () -> placeOrder(line(first, 100_000, new BigDecimal("100000.01"))));
        assertRefusedWithoutChange(400, 5026,
                () -> placeOrder(line(first, 1, sixBillion), line(second, 1, sixBillion)));
        assertRefusedWithoutChange(400, 5026,
                () -> placeOrder(line(first, 1, LIMIT), line(second, 1, new BigDecimal("0.01"))));

        long order = order(line(second, 1));
        assertRefusedWithoutChange(400, 5026, () -> editOrder(order, line(first, 100_000, 100_001)));
        assertRefusedWithoutChange(400, 5026,
                () -> editOrder(order, line(first, 1, sixBillion), line(second, 1, sixBillion)));
        assertThat(held(order)).isEqualTo(Map.of(second, 1));
    }

    @Test
    void aPriceWithThreeDecimalsIsAValidationErrorOnThatLine() {
        long product = stocked(10);
        BigDecimal price = new BigDecimal("1000.005");

        Reply created = assertRefusedWithoutChange(400, 9999, () -> placeOrder(line(product, 1, price)));
        assertThat(Reply.keys(created.data())).containsExactly("items[0].price");

        long order = order(line(product, 1));
        assertRefusedWithoutChange(400, 9999, () -> editOrder(order, line(product, 1, price)));
        ok(editOrder(order, line(product, 1, new BigDecimal("1000.05"))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[null]", "[{\"productId\":%d,\"quantity\":1,\"price\":1},null]"})
    void aNullLineIsAValidationError(String items) {
        long product = stocked(10);
        long order = order(line(product, 1));
        String lines = items.formatted(product);

        assertRefusedWithoutChange(400, 9999,
                () -> api.post("/orders", admin, "{\"customerId\":" + customer + ",\"items\":" + lines + "}"));
        assertRefusedWithoutChange(400, 9999,
                () -> api.put("/orders/" + order, admin, "{\"items\":" + lines + "}"));
    }
}
