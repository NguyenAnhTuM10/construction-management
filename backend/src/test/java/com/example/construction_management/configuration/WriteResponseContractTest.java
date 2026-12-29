package com.example.construction_management.configuration;

import com.example.construction_management.support.Account;
import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.Reply;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * AC N3: phản hồi khi ghi dữ liệu giữ nguyên thứ tự trường, dạng ngày giờ, số tiền có phần thập phân và trường null.
 * Giờ do ứng dụng tự sinh được thay bằng &lt;now&gt; sau khi đã kiểm đúng dạng ISO; id được thay bằng tên của nó.
 */
class WriteResponseContractTest extends ApiTest {

    private Account admin;
    private String token;

    @BeforeEach
    void prepare() {
        admin = data.account("ADMIN");
        token = api.token(admin);
    }

    @Test
    void aCreatedCustomerKeepsItsShape() {
        Reply reply = api.post("/customers", token, "{\"name\":\"Khách Chụp Lại\"}");
        long id = id(reply, "$.data.id");

        assertThat(reply.status() + " " + shape(reply).replace("\"id\":" + id, "\"id\":<customer>"))
                .isEqualTo("200 {\"success\":true,\"code\":1000,\"message\":\"Customer created successfully\",\"data\":{"
                + "\"id\":<customer>,\"name\":\"Khách Chụp Lại\",\"email\":null,\"phone\":null,\"address\":null,"
                + "\"debt\":0},\"timestamp\":\"*\"}");
    }

    @Test
    void aCreatedOrderAndItsPaymentKeepTheirShape() {
        long customer = data.customer();
        long category = data.category();
        long product = data.product(category);
        jdbc.update("UPDATE customers SET name = 'Khách Đơn' WHERE id = ?", customer);
        jdbc.update("UPDATE products SET name = 'Xi măng', code = 'XM-CHUP' WHERE id = ?", product);
        jdbc.update("UPDATE employees SET name = 'Người Bán' WHERE id = ?", admin.employeeId());

        Reply created = api.post("/orders", token, "{\"customerId\":" + customer + ",\"items\":[{\"productId\":"
                + product + ",\"quantity\":3,\"price\":1500.5}]}");
        assertThat(created.status()).as("%s", created).isEqualTo(201);
        long order = id(created, "$.data.id");
        long item = id(created, "$.data.items[0].id");

        assertThat(shape(created)
                .replace("\"items\":[{\"id\":" + item + ",", "\"items\":[{\"id\":<item>,")
                .replace("\"data\":{\"id\":" + order + ",", "\"data\":{\"id\":<order>,")
                .replace("\"customerId\":" + customer, "\"customerId\":<customer>")
                .replace("\"employeeId\":" + admin.employeeId(), "\"employeeId\":<employee>")
                .replace("\"productId\":" + product, "\"productId\":<product>"))
                .isEqualTo("{\"success\":true,\"code\":1000,\"message\":\"Tạo đơn hàng thành công\",\"data\":{\"id\":<order>,"
                + "\"customerId\":<customer>,\"customerName\":\"Khách Đơn\",\"employeeId\":<employee>,"
                + "\"employeeName\":\"Người Bán\",\"total\":4501.5,\"status\":\"PENDING\","
                + "\"statusDescription\":\"Chờ xử lý\",\"createdDate\":\"<now>\",\"items\":[{\"id\":<item>,"
                + "\"productId\":<product>,\"productCode\":\"XM-CHUP\",\"productName\":\"Xi măng\",\"quantity\":3,"
                + "\"price\":1500.5,\"subtotal\":4501.5}],\"paidAmount\":0,\"remainingDebt\":4501.5,"
                + "\"paymentStatus\":\"UNPAID\",\"paymentCount\":0,"
                // 1c (AC D3, G2): trường mới đứng cuối
                + "\"stockStatus\":\"RESERVED\"},\"timestamp\":\"*\"}");

        Reply paid = api.post("/payments", token, "{\"orderId\":" + order
                + ",\"amount\":1000.25,\"paymentDate\":\"2026-12-20T10:11:12.120\",\"paymentMethod\":\"CASH\"}");
        long payment = id(paid, "$.data.id");

        assertThat(paid.status() + " " + shape(paid)
                .replace("\"id\":" + payment + ",", "\"id\":<payment>,")
                .replace("\"orderId\":" + order, "\"orderId\":<order>")
                .replace("\"customerId\":" + customer, "\"customerId\":<customer>")
                .replace(admin.username(), "<username>"))
                .isEqualTo("201 {\"success\":true,\"code\":1000,\"message\":\"Success\",\"data\":{\"id\":<payment>,"
                + "\"orderId\":<order>,\"orderTotal\":4501.50,\"orderPaidAmount\":1000.25,"
                + "\"orderRemainingDebt\":3501.25,\"orderPaymentStatus\":\"PARTIAL\",\"customerId\":<customer>,"
                + "\"customerName\":\"Khách Đơn\",\"amount\":1000.25,\"paymentDate\":\"2026-12-20T10:11:12.12\","
                + "\"paymentMethod\":\"CASH\",\"reference\":null,\"note\":null,\"createdByUsername\":\"<username>\","
                + "\"createdDate\":\"<now>\"},\"timestamp\":\"*\"}");

        // Đọc lại từ database: số tiền mang đúng hai số lẻ, ngày giờ giữ phần lẻ của giây
        assertThat(shape(api.get("/payments/" + payment, token))
                .replace("\"id\":" + payment + ",", "\"id\":<payment>,")
                .replace("\"orderId\":" + order, "\"orderId\":<order>")
                .replace("\"customerId\":" + customer, "\"customerId\":<customer>")
                .replace(admin.username(), "<username>"))
                .isEqualTo("{\"success\":true,\"code\":1000,\"message\":\"Success\",\"data\":{\"id\":<payment>,"
                + "\"orderId\":<order>,\"orderTotal\":4501.50,\"orderPaidAmount\":1000.25,"
                + "\"orderRemainingDebt\":3501.25,\"orderPaymentStatus\":\"PARTIAL\",\"customerId\":<customer>,"
                + "\"customerName\":\"Khách Đơn\",\"amount\":1000.25,\"paymentDate\":\"2026-12-20T10:11:12.12\","
                + "\"paymentMethod\":\"CASH\",\"reference\":null,\"note\":null,\"createdByUsername\":\"<username>\","
                + "\"createdDate\":\"<now>\"},\"timestamp\":\"*\"}");
        assertThat(jdbc.queryForObject("SELECT paid_amount FROM orders WHERE id = ?", BigDecimal.class, order))
                .isEqualByComparingTo("1000.25");
    }

    private static long id(Reply reply, String path) {
        assertThat(reply.is2xx()).as("%s", reply).isTrue();
        return JsonPath.<Number>read(reply.body(), path).longValue();
    }

    private static String shape(Reply reply) {
        return reply.body()
                .replaceAll("\"timestamp\":\"\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}\"", "\"timestamp\":\"*\"")
                .replaceAll("\"(createdDate|updatedDate|createdAt|updatedAt)\":"
                        + "\"\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}(:\\d{2}(\\.\\d{1,9})?)?\"", "\"$1\":\"<now>\"");
    }
}
