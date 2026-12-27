package com.example.construction_management.order;

import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.DatabaseSnapshot;
import com.example.construction_management.support.Reply;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC G13: thu tiền không quá số còn nợ. */
class PaymentLimitTest extends ApiTest {

    private long customer;
    private long employee;
    private long product;
    private String token;

    @BeforeEach
    void createData() {
        customer = data.customer();
        jdbc.update("UPDATE customers SET debt = 1000000 WHERE id = ?", customer);
        employee = data.employee();
        product = data.product(data.category());
        token = tokenFor("ACCOUNTANT");
    }

    @Test
    void payingMoreThanWhatIsLeftIsRefusedAndTellsWhatIsLeft() {
        long order = order(0L, 1_000_000L);
        assertThat(pay(order, "300000").status()).isEqualTo(201);

        assertRefusedNaming(order, "700001", "700000");
    }

    @Test
    void theLimitOfALegacyOrderIsTotalMinusPaid() {
        assertRefusedNaming(order(null, null), "1000001", "1000000");
    }

    @Test
    void payingExactlyWhatIsLeftClosesTheOrder() {
        long order = order(300_000L, 700_000L);

        Reply reply = pay(order, "700000");

        assertThat(reply.status()).as(reply.toString()).isEqualTo(201);
        assertThat(jdbc.queryForObject("SELECT remaining_debt FROM orders WHERE id = ?", Long.class, order)).isZero();
        assertThat(text("SELECT payment_status FROM orders WHERE id = ?", order)).isEqualTo("PAID");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "-700000", "0.001", "10.005"})
    void zeroNegativeOrTooPreciseAmountsWriteNothing(String amount) {
        long order = order(300_000L, 700_000L);
        Map<String, Long> before = DatabaseSnapshot.checksums(jdbc);

        Reply reply = pay(order, amount);

        assertThat(reply.status()).as(reply.toString()).isEqualTo(400);
        assertThat(reply.json().path("success").asBoolean()).isFalse();
        assertThat(DatabaseSnapshot.checksums(jdbc)).isEqualTo(before);
    }

    @Test
    void aCancelledOrderTakesNoMoney() {
        long order = data.order(customer, employee, product, "CANCELLED", 1_000_000, 0L, 1_000_000L);
        Map<String, Long> before = DatabaseSnapshot.checksums(jdbc);

        Reply reply = pay(order, "1000");

        assertThat(reply.status()).as(reply.toString()).isEqualTo(409);
        assertThat(reply.json().path("message").asString()).contains("hủy");
        assertThat(DatabaseSnapshot.checksums(jdbc)).isEqualTo(before);
    }

    @Test
    void aPaidOrderTakesNoMoreMoney() {
        long order = order(1_000_000L, 0L);
        Map<String, Long> before = DatabaseSnapshot.checksums(jdbc);

        Reply reply = pay(order, "1");

        assertThat(reply.status()).as(reply.toString()).isEqualTo(400);
        assertThat(DatabaseSnapshot.checksums(jdbc)).isEqualTo(before);
    }

    private void assertRefusedNaming(long order, String amount, String left) {
        Map<String, Long> before = DatabaseSnapshot.checksums(jdbc);

        Reply reply = pay(order, amount);

        assertThat(reply.status()).as(reply.toString()).isEqualTo(400);
        assertThat(reply.json().path("success").asBoolean()).isFalse();
        assertThat(reply.json().path("message").asString()).contains(left);
        assertThat(DatabaseSnapshot.checksums(jdbc)).isEqualTo(before);
    }

    private long order(Long paid, Long remaining) {
        return data.order(customer, employee, product, "PENDING", 1_000_000, paid, remaining);
    }

    private Reply pay(long order, String amount) {
        return api.post("/payments", token, Map.of("orderId", order, "amount", new java.math.BigDecimal(amount),
                "paymentDate", "2025-03-01T08:00:00", "paymentMethod", "CASH"));
    }
}
