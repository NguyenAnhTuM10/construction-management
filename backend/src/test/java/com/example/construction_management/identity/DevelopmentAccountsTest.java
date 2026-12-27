package com.example.construction_management.identity;

import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.Reply;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC C2: profile dev có sẵn bốn tài khoản. */
class DevelopmentAccountsTest extends ApiTest {

    @ParameterizedTest
    @CsvSource({"admin1,admin123,ADMIN", "sale1,sale123,SALE", "accountant1,accountant123,ACCOUNTANT",
            "warehouse1,warehouse123,WAREHOUSE"})
    void theAccountLogsInWithItsRole(String username, String password, String role) {
        String token = api.login(username, password).access();

        assertThat(api.get("/auth/me", token).data().path("role").asString()).isEqualTo(role);
    }

    @ParameterizedTest
    @CsvSource({"sale1", "accountant1", "warehouse1"})
    void theStaffAccountAlreadyHasAnEmployee(String username) {
        assertThat(jdbc.queryForObject("SELECT employee_id FROM users WHERE username = ?", Long.class, username))
                .isNotNull();
    }

    @Test
    void sale1CreatesAnOrderStraightAway() {
        String token = api.login("sale1", "sale123").access();

        Reply reply = api.post("/orders", token, Map.of("customerId", data.customer(), "items",
                List.of(Map.of("productId", data.product(data.category()), "quantity", 1, "price", 2000))));

        assertThat(reply.status()).as(reply.toString()).isEqualTo(201);
        assertThat(reply.data().path("employeeId").asLong()).isEqualTo(
                jdbc.queryForObject("SELECT employee_id FROM users WHERE username = 'sale1'", Long.class));
    }
}
