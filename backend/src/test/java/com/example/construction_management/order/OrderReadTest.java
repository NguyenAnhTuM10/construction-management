package com.example.construction_management.order;

import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.Reply;
import tools.jackson.databind.JsonNode;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** AC G12, G16: danh sách đơn có số đã trả và còn nợ; chi tiết đơn có đủ sản phẩm. */
class OrderReadTest extends ApiTest {

    private static final List<String> OLD_KEYS = List.of("id", "customerId", "customerName", "employeeId",
            "employeeName", "total", "status", "statusDescription", "createdDate", "itemCount");

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private long customer;
    private long employee;
    private long product;

    @BeforeEach
    void createData() {
        customer = data.customer();
        employee = data.employee();
        product = data.product(data.category());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "SALE", "ACCOUNTANT"})
    void everyOrderListSaysWhatWasPaidAndWhatIsStillOwed(String role) {
        long unpaid = order(0L, 4000L);
        long partial = order(1500L, 2500L);
        long paid = order(4000L, 0L);
        long legacy = order(null, null);
        long legacyPartlyPaid = order(1000L, null);
        String token = tokenFor(role);
        List<String> expectedKeys = new ArrayList<>(OLD_KEYS);
        expectedKeys.addAll(List.of("paidAmount", "remainingDebt", "stockStatus"));

        for (String path : listPaths()) {
            Reply reply = api.get(path, token);
            assertThat(reply.status()).as(path + " " + reply).isEqualTo(200);

            assertThat(Reply.keys(find(reply, unpaid))).as(path).containsExactlyElementsOf(expectedKeys);
            assertMoney(path, find(reply, unpaid), 0, 4000);
            assertMoney(path, find(reply, partial), 1500, 2500);
            assertMoney(path, find(reply, paid), 4000, 0);
            assertMoney(path, find(reply, legacy), 0, 4000);
            assertMoney(path, find(reply, legacyPartlyPaid), 1000, 3000);
        }
    }

    @Test
    void theWarehouseSeesNeitherPaidAmountNorDebt() {
        long order = order(1500L, 2500L);
        String token = tokenFor("WAREHOUSE");
        List<String> expectedKeys = new ArrayList<>(OLD_KEYS);
        expectedKeys.add("stockStatus");

        for (String path : listPaths()) {
            Reply reply = api.get(path, token);
            assertThat(reply.status()).as(path + " " + reply).isEqualTo(200);

            assertThat(Reply.keys(find(reply, order))).as(path).containsExactlyElementsOf(expectedKeys);
            assertThat(reply.body()).as(path).doesNotContain("paidAmount", "remainingDebt");
        }
    }

    /** Bản cũ đã tốn một truy vấn dòng hàng cho mỗi đơn (itemCount); hai trường mới không được tốn thêm. */
    @Test
    void theTwoNewFieldsAddNoQueryPerOrder() {
        String token = tokenFor("ADMIN");
        paidOrders(3);
        long withThree = statementsToList(token, 3);
        paidOrders(9);
        long withTwelve = statementsToList(token, 12);

        assertThat(withTwelve - withThree).as("3 đơn: %d, 12 đơn: %d", withThree, withTwelve)
                .isLessThanOrEqualTo(9);
    }

    @ParameterizedTest
    @CsvSource({"ADMIN", "SALE", "ACCOUNTANT", "WAREHOUSE"})
    void theOrderDetailNamesEveryProduct(String role) {
        long order = order(0L, 4000L);

        Reply reply = api.get("/orders/" + order, tokenFor(role));

        assertThat(reply.status()).as(reply.toString()).isEqualTo(200);
        JsonNode item = reply.data().path("items").path(0);
        assertThat(item.path("productId").asLong()).isEqualTo(product);
        assertThat(item.path("productCode").asString())
                .isEqualTo(text("SELECT code FROM products WHERE id = ?", product));
        assertThat(item.path("productName").asString())
                .isEqualTo(text("SELECT name FROM products WHERE id = ?", product));
    }

    private long order(Long paid, Long remaining) {
        return data.order(customer, employee, product, "PENDING", 4000, paid, remaining);
    }

    private void paidOrders(int howMany) {
        for (int i = 0; i < howMany; i++) {
            data.payment(order(1000L, 3000L), customer, null);
        }
    }

    private long statementsToList(String token, int expectedSize) {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        boolean wasEnabled = statistics.isStatisticsEnabled();
        statistics.setStatisticsEnabled(true);
        try {
            long before = statistics.getPrepareStatementCount();
            Reply reply = api.get("/orders/customer/" + customer, token);
            long used = statistics.getPrepareStatementCount() - before;
            assertThat(reply.data().size()).as(reply.toString()).isEqualTo(expectedSize);
            assertThat(used).as("bộ đếm truy vấn hoạt động").isPositive();
            return used;
        } finally {
            statistics.setStatisticsEnabled(wasEnabled);
        }
    }

    private List<String> listPaths() {
        return List.of("/orders", "/orders/customer/" + customer, "/orders/employee/" + employee,
                "/orders/status/PENDING", "/orders/date-range?start=2000-01-01T00:00:00&end=2100-01-01T00:00:00");
    }

    private static JsonNode find(Reply reply, long id) {
        for (JsonNode order : reply.data()) {
            if (order.path("id").asLong() == id) {
                return order;
            }
        }
        throw new AssertionError("Không thấy đơn " + id + " trong " + reply);
    }

    private static void assertMoney(String path, JsonNode order, long paid, long remaining) {
        assertThat(order.path("paidAmount").isNumber()).as("%s paidAmount: %s", path, order).isTrue();
        assertThat(order.path("remainingDebt").isNumber()).as("%s remainingDebt: %s", path, order).isTrue();
        assertThat(order.path("paidAmount").decimalValue()).as("%s %s", path, order)
                .isEqualByComparingTo(String.valueOf(paid));
        assertThat(order.path("remainingDebt").decimalValue()).as("%s %s", path, order)
                .isEqualByComparingTo(String.valueOf(remaining));
    }
}
