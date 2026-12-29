package com.example.construction_management.security;

import com.example.construction_management.support.Account;
import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.DatabaseSnapshot;
import com.example.construction_management.support.Dataset;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC D1, D5, D9: lệnh ghi được phép thì chạy được với dữ liệu thật; bị từ chối thì dữ liệu giữ nguyên. */
class BusinessPermissionTest extends ApiTest {

    private Dataset set;

    @BeforeEach
    void createData() {
        set = Dataset.create(data);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SALE", "ACCOUNTANT", "WAREHOUSE", "USER"})
    void onlyAdminChangesTheOrderStatusEvenToCancelled(String role) {
        Reply reply = api.patch(orderPath() + "/status", tokenFor(role), Map.of("status", "CANCELLED"));

        assertThat(reply.status()).isEqualTo(403);
        assertThat(orderStatus()).isEqualTo("PENDING");
    }

    @Test
    void adminChangesTheOrderStatus() {
        assertSuccess(api.patch(orderPath() + "/status", tokenFor("ADMIN"), Map.of("status", "CONFIRMED")));

        assertThat(orderStatus()).isEqualTo("CONFIRMED");
    }

    @Test
    void saleCreatesAndCancelsAnOrderAndCreatesACustomer() {
        Account sale = data.account("SALE");
        String token = api.token(sale);

        Reply created = api.post("/orders", token, Map.of("customerId", set.customer(), "employeeId",
                sale.employeeId(), "items", List.of(Map.of("productId", set.product(), "quantity", 1, "price", 2000))));
        assertSuccess(created);
        assertSuccess(api.post("/orders/" + created.data().path("id").asLong() + "/cancel", token, null));
        assertSuccess(api.post("/customers", token, Map.of("name", TestData.unique("Khách "))));
    }

    @Test
    void warehouseCreatesStockDocumentsUnderItsOwnName() {
        Account keeper = data.account("WAREHOUSE");
        String token = api.token(keeper);

        Reply created = api.post("/inventory/transactions", token, Map.of(
                "warehouseId", set.warehouse(), "type", "IN", "reason", "PURCHASE", "supplierId", set.supplier(),
                "transactionDate", "2025-03-01T08:00:00",
                "createdBy", set.owner().id(), "createdByUsername", set.owner().username(),
                "items", List.of(Map.of("productId", set.product(), "quantity", 3, "unitPrice", 1000))));

        assertSuccess(created);
        assertThat(created.data().path("createdByUsername").asString()).isEqualTo(keeper.username());
        assertSuccess(api.post("/inventory/transactions/" + created.data().path("id").asLong() + "/complete",
                token, null));
        assertSuccess(api.post("/suppliers", token, Map.of("name", TestData.unique("NCC "),
                "code", TestData.unique("C"))));
        assertSuccess(api.post("/warehouses", token, Map.of("name", TestData.unique("Kho "),
                "code", TestData.unique("K"))));
    }

    @Test
    void accountantRecordsAPaymentUnderItsOwnNameAndASalary() {
        Account accountant = data.account("ACCOUNTANT");
        String token = api.token(accountant);

        Reply paid = api.post("/payments", token, Map.of("orderId", set.order(), "amount", 500,
                "paymentDate", "2025-03-01T08:00:00", "paymentMethod", "CASH"));
        assertSuccess(paid);
        assertThat(jdbc.queryForObject("SELECT created_by FROM payments WHERE id = ?", Long.class,
                paid.data().path("id").asLong())).isEqualTo(accountant.id());

        assertSuccess(api.post("/salaries", token,
                Map.of("employeeId", data.employee(), "month", 4, "year", 2025)));
    }

    @Test
    void adminManagesTheCatalogAndStaff() {
        String token = tokenFor("ADMIN");

        assertSuccess(api.post("/categories", token, Map.of("name", TestData.unique("DM "))));
        assertSuccess(api.post("/departments", token, Map.of("name", TestData.unique("PB "))));
        assertSuccess(api.post("/products", token, Map.of("code", TestData.unique("SP"), "name", "Hàng mới",
                "categoryId", set.category(), "unit", "cái", "buyPrice", 1, "sellPrice", 2)));
        assertSuccess(api.post("/tasks", token, Map.of("title", "Kiểm kho", "assignedTo", set.employee(),
                "priority", "LOW", "deadline", "2099-01-01T08:00:00")));
    }

    @Test
    void updatingAProductCannotChangeItsStock() {
        Reply reply = api.put("/products/" + set.product(), tokenFor("ADMIN"), Map.of(
                "code", TestData.unique("SP"), "name", "Đổi tên", "categoryId", set.category(), "unit", "cái",
                "buyPrice", 1, "sellPrice", 2, "stock", 999999));

        assertSuccess(reply);
        assertThat(jdbc.queryForObject("SELECT on_hand FROM product_stock WHERE product_id = ?", Integer.class,
                set.product())).isEqualTo(100);
    }

    @ParameterizedTest
    @ValueSource(strings = {"USER", "ACCOUNTANT"})
    void deniedWritesOnRealRowsChangeNothing(String role) {
        String token = tokenFor(role);
        List<String> paths = List.of(orderPath(), "/products/" + set.product(), "/categories/" + set.category(),
                "/customers/" + set.customer(), "/warehouses/" + set.warehouse(), "/suppliers/" + set.supplier(),
                "/employees/" + set.employee(), "/departments/" + set.department(),
                "/inventory/transactions/" + set.transaction());

        Map<String, Long> before = DatabaseSnapshot.checksums(jdbc);

        assertThat(paths).allSatisfy(path -> {
            assertThat(api.delete(path, token).status()).as("DELETE " + path).isEqualTo(403);
            assertThat(api.put(path, token, Map.of("name", "bi-sua")).status()).as("PUT " + path).isIn(403, 405);
        });
        assertThat(DatabaseSnapshot.checksums(jdbc)).isEqualTo(before);
    }

    private String orderPath() {
        return "/orders/" + set.order();
    }

    private String orderStatus() {
        return text("SELECT status FROM orders WHERE id = ?", set.order());
    }

    private static void assertSuccess(Reply reply) {
        assertThat(reply.is2xx()).as(reply.toString()).isTrue();
    }
}
