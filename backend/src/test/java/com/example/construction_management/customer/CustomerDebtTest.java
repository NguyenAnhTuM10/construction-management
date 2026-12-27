package com.example.construction_management.customer;

import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.TestData;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC G1: sửa hoặc tạo khách không đổi công nợ. */
class CustomerDebtTest extends ApiTest {

    @ParameterizedTest
    @CsvSource({"ADMIN,5000000", "ADMIN,0", "ADMIN,", "SALE,5000000", "SALE,0", "SALE,"})
    void aNewCustomerOwesNothing(String role, Long sentDebt) {
        Reply reply = api.post("/customers", tokenFor(role), body(TestData.unique("Khách "), sentDebt));

        assertThat(reply.status()).as(reply.toString()).isEqualTo(200);
        long id = reply.data().path("id").asLong();
        assertThat(jdbc.queryForObject("SELECT debt FROM customers WHERE id = ?", java.math.BigDecimal.class, id))
                .isNotNull().isEqualByComparingTo("0");
    }

    @ParameterizedTest
    @CsvSource({"ADMIN,5000000", "ADMIN,0", "ADMIN,", "SALE,5000000", "SALE,0", "SALE,"})
    void editingACustomerKeepsItsDebt(String role, Long sentDebt) {
        long id = data.customer();
        jdbc.update("UPDATE customers SET debt = 700000 WHERE id = ?", id);
        String name = TestData.unique("Đổi tên ");

        Reply reply = api.put("/customers/" + id, tokenFor(role), body(name, sentDebt));

        assertThat(reply.status()).as(reply.toString()).isEqualTo(200);
        assertThat(text("SELECT name FROM customers WHERE id = ?", id)).isEqualTo(name);
        assertThat(jdbc.queryForObject("SELECT debt FROM customers WHERE id = ?", java.math.BigDecimal.class, id))
                .isNotNull().isEqualByComparingTo("700000");
    }

    private static Map<String, Object> body(String name, Long debt) {
        Map<String, Object> body = new HashMap<>(Map.of("name", name));
        if (debt != null) {
            body.put("debt", debt);
        }
        return body;
    }
}
