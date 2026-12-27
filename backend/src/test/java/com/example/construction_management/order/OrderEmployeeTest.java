package com.example.construction_management.order;

import com.example.construction_management.support.Account;
import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.DatabaseSnapshot;
import com.example.construction_management.support.Reply;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC G4–G7: đơn ghi cho nhân viên nào. */
class OrderEmployeeTest extends ApiTest {

    private static final long NO_SUCH_EMPLOYEE = 999_999_999L;

    private long customer;
    private long product;
    private long otherEmployee;

    @BeforeEach
    void createData() {
        customer = data.customer();
        product = data.product(data.category());
        otherEmployee = data.employee();
    }

    @Test
    void theOrderOfASaleBelongsToItsOwnEmployeeEvenWhenAnotherOneIsSent() {
        Account sale = data.account("SALE");

        Reply reply = create(sale, otherEmployee);

        assertCreatedFor(reply, sale.employeeId());
    }

    @Test
    void aSaleDoesNotHaveToSendAnEmployee() {
        Account sale = data.account("SALE");

        assertCreatedFor(create(sale, null), sale.employeeId());
    }

    @Test
    void anUnknownEmployeeSentByASaleIsIgnored() {
        Account sale = data.account("SALE");

        assertCreatedFor(create(sale, NO_SUCH_EMPLOYEE), sale.employeeId());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aSaleWithoutEmployeeCannotCreateAnOrder(boolean sendsSomeoneElse) {
        String token = api.token(data.accountWithoutEmployee("SALE"));
        Map<String, Long> before = DatabaseSnapshot.checksums(jdbc);

        Reply reply = api.post("/orders", token, body(sendsSomeoneElse ? otherEmployee : null));

        assertThat(reply.status()).as(reply.toString()).isEqualTo(400);
        assertThat(reply.json().path("success").asBoolean()).isFalse();
        assertThat(reply.json().path("message").asString()).containsIgnoringCase("nhân viên");
        assertThat(DatabaseSnapshot.checksums(jdbc)).isEqualTo(before);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, NO_SUCH_EMPLOYEE})
    void aSaleEditingAnOrderCannotMoveItToAnotherEmployee(long sent) {
        Account sale = data.account("SALE");
        long order = data.order(customer, sale.employeeId(), product);

        Reply reply = api.put("/orders/" + order, api.token(sale), Map.of(
                "employeeId", sent == 0 ? otherEmployee : sent,
                "items", List.of(Map.of("productId", product, "quantity", 3, "price", 2000))));

        assertThat(reply.status()).as(reply.toString()).isEqualTo(200);
        assertThat(employeeOf(order)).isEqualTo(sale.employeeId());
        assertThat(jdbc.queryForObject("SELECT quantity FROM order_items WHERE order_id = ?", Integer.class, order))
                .as("các trường khác vẫn sửa").isEqualTo(3);
    }

    @Test
    void anAdminEditingAnOrderCanMoveItToAnotherEmployee() {
        long order = data.order(customer, data.employee(), product);

        Reply reply = api.put("/orders/" + order, tokenFor("ADMIN"), Map.of("employeeId", otherEmployee));

        assertThat(reply.status()).as(reply.toString()).isEqualTo(200);
        assertThat(employeeOf(order)).isEqualTo(otherEmployee);
    }

    @Test
    void anAdminCreatesAnOrderForTheEmployeeItSends() {
        assertCreatedFor(create(data.account("ADMIN"), otherEmployee), otherEmployee);
    }

    @Test
    void anAdminWithoutEmployeeCanSendOne() {
        assertCreatedFor(create(data.accountWithoutEmployee("ADMIN"), otherEmployee), otherEmployee);
    }

    @Test
    void anAdminSendingNoEmployeeGetsItsOwn() {
        Account admin = data.account("ADMIN");

        assertCreatedFor(create(admin, null), admin.employeeId());
    }

    @Test
    void anAdminWithNeitherIsRefused() {
        String token = api.token(data.accountWithoutEmployee("ADMIN"));
        Map<String, Long> before = DatabaseSnapshot.checksums(jdbc);

        Reply reply = api.post("/orders", token, body(null));

        assertThat(reply.status()).as(reply.toString()).isEqualTo(400);
        assertThat(DatabaseSnapshot.checksums(jdbc)).isEqualTo(before);
    }

    @Test
    void anAdminSendingAnUnknownEmployeeGetsNotFound() {
        String token = tokenFor("ADMIN");
        Map<String, Long> before = DatabaseSnapshot.checksums(jdbc);

        Reply reply = api.post("/orders", token, body(NO_SUCH_EMPLOYEE));

        assertThat(reply.status()).as(reply.toString()).isEqualTo(404);
        assertThat(DatabaseSnapshot.checksums(jdbc)).isEqualTo(before);
    }

    private Reply create(Account account, Long employeeId) {
        return api.post("/orders", api.token(account), body(employeeId));
    }

    private Map<String, Object> body(Long employeeId) {
        Map<String, Object> body = new HashMap<>(Map.of("customerId", customer,
                "items", List.of(Map.of("productId", product, "quantity", 1, "price", 2000))));
        if (employeeId != null) {
            body.put("employeeId", employeeId);
        }
        return body;
    }

    private void assertCreatedFor(Reply reply, long employeeId) {
        assertThat(reply.status()).as(reply.toString()).isEqualTo(201);
        assertThat(employeeOf(reply.data().path("id").asLong())).isEqualTo(employeeId);
        assertThat(reply.data().path("employeeId").asLong()).isEqualTo(employeeId);
    }

    private Long employeeOf(long order) {
        return jdbc.queryForObject("SELECT employee_id FROM orders WHERE id = ?", Long.class, order);
    }
}
