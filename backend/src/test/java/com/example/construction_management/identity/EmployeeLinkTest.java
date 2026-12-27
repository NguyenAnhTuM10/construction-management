package com.example.construction_management.identity;

import com.example.construction_management.support.Account;
import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.DatabaseSnapshot;
import com.example.construction_management.support.Reply;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC G17: ADMIN gắn hoặc gỡ nhân viên cho tài khoản đã có. */
class EmployeeLinkTest extends ApiTest {

    private String admin;

    @BeforeEach
    void logIn() {
        admin = tokenFor("ADMIN");
    }

    @Test
    void afterBeingLinkedASaleCanCreateAnOrder() {
        Account sale = data.accountWithoutEmployee("SALE");
        String saleToken = api.token(sale);
        long employee = data.employee();

        Reply linked = link(admin, sale.id(), employee);

        assertLinked(linked, sale, employee);
        Reply order = api.post("/orders", saleToken, Map.of("customerId", data.customer(), "items",
                List.of(Map.of("productId", data.product(data.category()), "quantity", 1, "price", 2000))));
        assertThat(order.status()).as(order.toString()).isEqualTo(201);
        assertThat(order.data().path("employeeId").asLong()).isEqualTo(employee);
    }

    @Test
    void anAccountCanMoveToAnotherFreeEmployeeAndKeepTheSameOne() {
        Account sale = data.account("SALE");
        long employee = data.employee();

        assertLinked(link(admin, sale.id(), employee), sale, employee);
        assertLinked(link(admin, sale.id(), employee), sale, employee);
    }

    @Test
    void sendingNullRemovesTheLink() {
        Account sale = data.account("SALE");

        Reply reply = link(admin, sale.id(), null);

        assertThat(reply.status()).as(reply.toString()).isEqualTo(200);
        assertThat(employeeOf(sale)).isNull();
    }

    @Test
    void anEmployeeOfAnotherAccountCannotBeTaken() {
        Account owner = data.account("SALE");
        Account sale = data.accountWithoutEmployee("SALE");

        Reply reply = assertRefused(admin, sale.id(), owner.employeeId(), 409);

        assertThat(reply.json().path("success").asBoolean()).isFalse();
    }

    @Test
    void anUnknownEmployeeIsNotFound() {
        Reply reply = assertRefused(admin, data.account("SALE").id(), 999_999_999L, 404);

        assertThat(reply.json().path("message").asString()).containsIgnoringCase("nhân viên");
    }

    @ParameterizedTest
    @ValueSource(strings = {"SALE", "ACCOUNTANT", "WAREHOUSE", "USER"})
    void onlyAdminLinksEmployees(String role) {
        Account caller = data.account(role);
        String token = api.token(caller);

        assertRefused(token, data.accountWithoutEmployee("SALE").id(), data.employee(), 403);
        assertRefused(token, caller.id(), null, 403);
    }

    private Reply link(String token, long userId, Long employeeId) {
        return api.put("/admin/users/" + userId + "/employee", token,
                Collections.singletonMap("employeeId", employeeId));
    }

    private Reply assertRefused(String token, long userId, Long employeeId, int status) {
        Map<String, Long> before = DatabaseSnapshot.checksums(jdbc);

        Reply reply = link(token, userId, employeeId);

        assertThat(reply.status()).as(reply.toString()).isEqualTo(status);
        assertThat(DatabaseSnapshot.checksums(jdbc)).isEqualTo(before);
        return reply;
    }

    private void assertLinked(Reply reply, Account account, long employee) {
        assertThat(reply.status()).as(reply.toString()).isEqualTo(200);
        // Hợp đồng chỉ nói trả UserResponse; /admin có nơi bọc ApiResponse, có nơi không
        var user = reply.json().has("data") ? reply.data() : reply.json();
        assertThat(user.path("id").asLong()).as(reply.toString()).isEqualTo(account.id());
        assertThat(user.path("employeeId").asLong()).isEqualTo(employee);
        assertThat(employeeOf(account)).isEqualTo(employee);
    }

    private Long employeeOf(Account account) {
        return jdbc.queryForObject("SELECT employee_id FROM users WHERE id = ?", Long.class, account.id());
    }
}
