package com.example.construction_management.catalog;

import com.example.construction_management.support.Account;
import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.DatabaseSnapshot;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC G14: lỗi nghiệp vụ trả đúng mã 4xx và thông báo, không ghi gì. */
class BusinessErrorTest extends ApiTest {

    private String token;

    @BeforeEach
    void logIn() {
        token = tokenFor("ADMIN");
    }

    @ParameterizedTest
    @CsvSource({"GET,/departments,phòng ban", "PUT,/departments,phòng ban", "DELETE,/departments,phòng ban",
            "GET,/suppliers,nhà cung cấp", "PUT,/suppliers,nhà cung cấp", "DELETE,/suppliers,nhà cung cấp"})
    void anUnknownDepartmentOrSupplierIsNotFoundByName(String method, String resource, String subject) {
        Object body = method.equals("PUT") ? Map.of("name", TestData.unique("X ")) : null;

        Reply reply = assertRefused(HttpMethod.valueOf(method), resource + "/999999999", body, 404);

        assertThat(reply.json().path("message").asString()).containsIgnoringCase(subject);
    }

    @Test
    void aWarehouseCodeCannotBeUsedTwice() {
        String code = text("SELECT code FROM warehouses WHERE id = ?", data.warehouse());

        assertRefused(HttpMethod.POST, "/warehouses", Map.of("code", code, "name", "Kho trùng"), 409);
        assertRefused(HttpMethod.PUT, "/warehouses/" + data.warehouse(),
                Map.of("code", code, "name", "Kho trùng"), 409);
    }

    @Test
    void aSupplierCodeCannotBeUsedTwice() {
        String code = text("SELECT code FROM suppliers WHERE id = ?", data.supplier());

        assertRefused(HttpMethod.POST, "/suppliers", Map.of("code", code, "name", "NCC trùng"), 409);
    }

    @Test
    void aDepartmentWithEmployeesCannotBeDeleted() {
        long department = jdbc.queryForObject("SELECT department_id FROM employees WHERE id = ?", Long.class,
                data.employee());

        assertRefused(HttpMethod.DELETE, "/departments/" + department, null, 409);
    }

    @ParameterizedTest
    @ValueSource(strings = {"IN_PROGRESS", "COMPLETED", "CANCELLED"})
    void onlyATaskStillToDoCanBeStarted(String status) {
        Account worker = data.account("SALE");
        long task = data.task(worker.employeeId(), data.account("ADMIN").id());
        jdbc.update("UPDATE tasks SET status = ? WHERE id = ?", status, task);
        token = api.token(worker);

        assertRefused(HttpMethod.POST, "/tasks/" + task + "/start", null, 409);
    }

    /** {@code application.yaml} của test trỏ ai-service vào cổng chết. */
    @Test
    void aForecastWithoutTheAiServiceSaysTheServiceIsUnavailable() {
        long transaction = data.transaction(data.warehouse(), data.product(data.category()), null, null);
        // Chỉ sản phẩm có phiếu xuất đã hoàn thành gần đây mới được gửi đi dự báo
        jdbc.update("UPDATE inventory_transactions SET type = 'OUT', status = 'COMPLETED', reason = 'SALE',"
                + " transaction_date = ? WHERE id = ?", LocalDateTime.now().minusDays(1), transaction);

        Reply reply = assertRefused(HttpMethod.POST, "/forecast/trigger", null, 503);

        assertThat(reply.json().path("message").asString()).containsIgnoringCase("dự báo");
    }

    private Reply assertRefused(HttpMethod method, String path, Object body, int status) {
        Map<String, Long> before = DatabaseSnapshot.checksums(jdbc);

        Reply reply = api.call(method, path, token, body);

        assertThat(reply.status()).as("%s %s: %s", method, path, reply).isEqualTo(status);
        assertThat(reply.json().path("success").asBoolean()).as(reply.toString()).isFalse();
        assertThat(DatabaseSnapshot.checksums(jdbc)).isEqualTo(before);
        return reply;
    }
}
