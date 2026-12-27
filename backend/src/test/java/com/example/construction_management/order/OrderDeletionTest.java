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

/** AC G2, G3: xóa đơn không được làm mất phiếu thu. */
class OrderDeletionTest extends ApiTest {

    private long customer;
    private long employee;
    private long product;
    private String token;

    @BeforeEach
    void createData() {
        customer = data.customer();
        employee = data.employee();
        product = data.product(data.category());
        token = tokenFor("ADMIN");
    }

    @Test
    void aCancelledOrderWithAPaymentIsKeptTogetherWithThePayment() {
        long order = order("CANCELLED");
        data.payment(order, customer, null);
        Map<String, Long> before = DatabaseSnapshot.checksums(jdbc);

        Reply reply = api.delete("/orders/" + order, token);

        assertThat(reply.status()).as(reply.toString()).isEqualTo(409);
        assertThat(reply.json().path("success").asBoolean()).isFalse();
        assertThat(reply.json().path("message").asString()).containsIgnoringCase("phiếu thu");
        assertThat(DatabaseSnapshot.checksums(jdbc)).isEqualTo(before);
    }

    @Test
    void aCancelledOrderWithoutPaymentsIsDeletedWithItsItems() {
        long order = order("CANCELLED");
        long paymentsBefore = count("payments");

        Reply reply = api.delete("/orders/" + order, token);

        assertThat(reply.status()).as(reply.toString()).isEqualTo(200);
        assertThat(rows("orders", "id", order)).isZero();
        assertThat(rows("order_items", "order_id", order)).isZero();
        assertThat(count("payments")).isEqualTo(paymentsBefore);
    }

    @ParameterizedTest
    @ValueSource(strings = {"PENDING", "CONFIRMED", "PROCESSING", "SHIPPING", "COMPLETED"})
    void anOrderThatIsNotCancelledCannotBeDeleted(String status) {
        long order = order(status);
        Map<String, Long> before = DatabaseSnapshot.checksums(jdbc);

        Reply reply = api.delete("/orders/" + order, token);

        assertThat(reply.status()).as(reply.toString()).isBetween(400, 499);
        assertThat(DatabaseSnapshot.checksums(jdbc)).isEqualTo(before);
    }

    private long order(String status) {
        return data.order(customer, employee, product, status, 4000, 0L, 4000L);
    }

    private long rows(String table, String column, long value) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?", Long.class, value);
    }
}
