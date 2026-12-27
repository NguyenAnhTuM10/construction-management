package com.example.construction_management.configuration;

import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.Reply;
import com.jayway.jsonpath.JsonPath;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.sql.Timestamp;

/**
 * AC N4: đầu vào lạ được nhận hay từ chối y như bản hiện tại. Kết quả của mỗi trường hợp là "trạng-thái code";
 * nếu được nhận thì kèm giá trị đã lưu xuống database, để thấy cả cách ép kiểu.
 * Không DTO request nào dùng kiểu nguyên thủy (int, long, boolean, double); mọi trường số là Long, Integer,
 * Double, BigDecimal hoặc Boolean, nên null luôn đọc được và do validation hoặc service xử lý.
 */
class RequestBodyContractTest extends ApiTest {

    private String admin;
    private long customer;
    private long product;
    private long order;
    private long employee;

    @BeforeEach
    void prepare() {
        admin = tokenFor("ADMIN");
        employee = data.employee();
        customer = data.customer();
        product = data.product(data.category());
        order = data.order(customer, employee, product, "PENDING", 1_000_000, 0L, 1_000_000L);
    }

    @Test
    void numbersOfAnOrderItemAreReadAsBefore() {
        SoftAssertions softly = new SoftAssertions();
        item(softly, "số nguyên", "2", "1500.5", "201 1000 2 x 1500.50");
        item(softly, "số lượng là chuỗi", "\"5\"", "1500", "201 1000 5 x 1500.00");
        item(softly, "số lượng là chuỗi có khoảng trắng", "\" 5 \"", "1500", "201 1000 5 x 1500.00");
        item(softly, "số lượng có phần lẻ", "2.7", "1500", "201 1000 2 x 1500.00");
        item(softly, "số lượng là chuỗi có phần lẻ", "\"2.7\"", "1500", "400 9006");
        item(softly, "số lượng null", "null", "1500", "400 9999 {items[0].quantity=Số lượng không được để trống}");
        item(softly, "số lượng chuỗi rỗng", "\"\"", "1500", "400 9999 {items[0].quantity=Số lượng không được để trống}");
        item(softly, "số lượng là chữ", "\"abc\"", "1500", "400 9006");
        item(softly, "số lượng là boolean", "true", "1500", "400 9006");
        item(softly, "số lượng quá lớn", "3000000000", "1500", "400 9006");
        item(softly, "số lượng có số 0 đứng đầu", "05", "1500", "400 9006");
        item(softly, "giá là chuỗi", "1", "\"1500.25\"", "201 1000 1 x 1500.25");
        item(softly, "giá dạng mũ", "1", "1.5e3", "201 1000 1 x 1500.00");
        item(softly, "giá null", "1", "null", "400 9999 {items[0].price=Giá không được để trống}");
        item(softly, "giá chuỗi rỗng", "1", "\"\"", "400 9999 {items[0].price=Giá không được để trống}");
        item(softly, "giá NaN", "1", "NaN", "400 9006");
        softly.assertAll();
    }

    @Test
    void theShapeOfTheBodyIsCheckedAsBefore() {
        String valid = "{\"name\":\"Khach la\"}";
        SoftAssertions softly = new SoftAssertions();
        name(softly, "trường lạ", "{\"name\":\"Khach la\",\"khongCo\":1}", "200 1000 Khach la");
        name(softly, "chữ thừa sau JSON", valid + " abc", "200 1000 Khach la");
        name(softly, "thêm một đối tượng sau JSON", valid + " {}", "200 1000 Khach la");
        name(softly, "thừa dấu ngoặc", valid + "}", "200 1000 Khach la");
        name(softly, "thừa dấu phẩy trong đối tượng", "{\"name\":\"Khach la\",}", "400 9006");
        name(softly, "có chú thích", "{/* x */\"name\":\"Khach la\"}", "400 9006");
        name(softly, "nháy đơn", "{'name':'Khach la'}", "400 9006");
        name(softly, "trùng tên trường", "{\"name\":\"Truoc\",\"name\":\"Sau\"}", "200 1000 Sau");
        name(softly, "tên trường khác hoa thường", "{\"Name\":\"Khach la\"}", "400 9999 {name=Tên khách hàng không được để trống}");
        name(softly, "chuỗi là số", "{\"name\":123}", "200 1000 123");
        name(softly, "chuỗi là boolean", "{\"name\":true}", "200 1000 true");
        name(softly, "chuỗi là đối tượng", "{\"name\":{}}", "400 9006");
        name(softly, "thân rỗng", "", "400 9006");
        name(softly, "thân là null", "null", "400 9006");
        name(softly, "thân là mảng", "[" + valid + "]", "400 9006");
        softly.assertAll();
    }

    @Test
    void datesAreReadAsBefore() {
        SoftAssertions softly = new SoftAssertions();
        payment(softly, "đủ giây", "\"2026-12-20T10:11:12\"", "201 1000 2026-12-20T10:11:12");
        payment(softly, "không có giây", "\"2026-12-20T10:11\"", "201 1000 2026-12-20T10:11");
        payment(softly, "có micro giây", "\"2026-12-20T10:11:12.123456\"", "201 1000 2026-12-20T10:11:12.123456");
        payment(softly, "có múi giờ Z", "\"2026-12-20T10:11:12Z\"", "201 1000 2026-12-20T10:11:12");
        payment(softly, "có múi giờ +07:00", "\"2026-12-20T10:11:12+07:00\"", "400 9006");
        payment(softly, "dấu cách thay T", "\"2026-12-20 10:11:12\"", "400 9006");
        payment(softly, "chỉ có ngày", "\"2026-12-20\"", "400 9006");
        payment(softly, "ngày kiểu Việt Nam", "\"20/12/2026\"", "400 9006");
        payment(softly, "ngày không tồn tại", "\"2026-02-30T10:00:00\"", "400 9006");
        payment(softly, "mảng số", "[2026,12,20,10,11,12]", "201 1000 2026-12-20T10:11:12");
        payment(softly, "số epoch", "1797761472", "400 9006");
        payment(softly, "chuỗi rỗng", "\"\"", "400 9999 {paymentDate=Ngày thanh toán không được để trống}");
        payment(softly, "null", "null", "400 9999 {paymentDate=Ngày thanh toán không được để trống}");
        softly.assertAll();
    }

    @Test
    void enumsAreReadAsBefore() {
        SoftAssertions softly = new SoftAssertions();
        status(softly, "đúng tên", "\"CONFIRMED\"", "200 1000 CONFIRMED");
        status(softly, "chữ thường", "\"confirmed\"", "400 9006");
        status(softly, "có khoảng trắng", "\" CONFIRMED \"", "200 1000 CONFIRMED");
        status(softly, "tên lạ", "\"SHIPPED\"", "400 9006");
        status(softly, "chuỗi rỗng", "\"\"", "400 9006");
        status(softly, "số thứ tự", "1", "200 1000 CONFIRMED");
        status(softly, "số thứ tự dạng chuỗi", "\"1\"", "200 1000 CONFIRMED");
        status(softly, "số ngoài khoảng", "99", "400 9006");
        status(softly, "null", "null", "400 9999 {status=Trạng thái không được để trống}");
        softly.assertAll();
    }

    @Test
    void booleansAreReadAsBefore() {
        long user = data.account("SALE").id();
        SoftAssertions softly = new SoftAssertions();
        for (String[] each : new String[][]{
                {"true", "200 1000 1"}, {"\"true\"", "200 1000 1"}, {"\"TRUE\"", "200 1000 1"}, {"1", "200 1000 1"}, {"0", "200 1000 0"}, {"\"1\"", "400 9006"},
                {"\"yes\"", "400 9006"}, {"\"\"", "400 9999 {locked=Locked status is required}"}, {"null", "400 9999 {locked=Locked status is required}"}}) {
            jdbc.update("UPDATE users SET locked = false WHERE id = ?", user);
            Reply reply = api.call(HttpMethod.PATCH, "/admin/users/" + user + "/lock", admin,
                    "{\"locked\":" + each[0] + "}");
            softly.assertThat(outcome(reply, "SELECT locked FROM users WHERE id = " + user))
                    .as("locked=%s", each[0]).isEqualTo(each[1]);
        }
        softly.assertAll();
    }

    @Test
    void optionalNumbersWithDefaultsAcceptNullAsBefore() {
        SoftAssertions softly = new SoftAssertions();
        salary(softly, "không gửi trường tùy chọn", 1, "", "201 1000 22 22 0 0");
        salary(softly, "gửi null", 2,
                ",\"workDays\":null,\"actualWorkDays\":null,\"leaveDays\":null,\"overtimeHours\":null", "500 9998");
        salary(softly, "gửi chuỗi số", 3,
                ",\"workDays\":\"20\",\"actualWorkDays\":\"19\",\"leaveDays\":\"1\",\"overtimeHours\":\"2.5\"", "201 1000 20 19 1 2.5");
        salary(softly, "gửi chuỗi rỗng", 4,
                ",\"workDays\":\"\",\"actualWorkDays\":\"\",\"leaveDays\":\"\",\"overtimeHours\":\"\"", "500 9998");
        softly.assertAll();
    }

    private void item(SoftAssertions softly, String what, String quantity, String price, String expected) {
        Reply reply = api.post("/orders", admin, "{\"customerId\":" + customer + ",\"employeeId\":" + employee
                + ",\"items\":[{\"productId\":" + product + ",\"quantity\":" + quantity + ",\"price\":" + price + "}]}");
        softly.assertThat(outcome(reply, "SELECT CONCAT(quantity, ' x ', price) FROM order_items "
                + "ORDER BY id DESC LIMIT 1")).as(what).isEqualTo(expected);
    }

    private void name(SoftAssertions softly, String what, String body, String expected) {
        Reply reply = api.post("/customers", admin, body);
        softly.assertThat(outcome(reply, "SELECT name FROM customers ORDER BY id DESC LIMIT 1"))
                .as(what).isEqualTo(expected);
        if (reply.is2xx()) {
            jdbc.update("DELETE FROM customers ORDER BY id DESC LIMIT 1");
        }
    }

    private void payment(SoftAssertions softly, String what, String date, String expected) {
        Reply reply = api.post("/payments", admin, "{\"orderId\":" + order
                + ",\"amount\":1,\"paymentMethod\":\"CASH\",\"paymentDate\":" + date + "}");
        // Đọc qua Timestamp để giá trị không phụ thuộc múi giờ của máy chạy test
        String result = reply.status() + " " + JsonPath.<Integer>read(reply.body(), "$.code");
        if (reply.is2xx()) {
            result += " " + jdbc.queryForObject("SELECT payment_date FROM payments ORDER BY id DESC LIMIT 1",
                    Timestamp.class).toLocalDateTime();
        } else if (reply.body().contains("\"data\":")) {
            result += " " + JsonPath.<Object>read(reply.body(), "$.data");
        }
        softly.assertThat(result).as(what).isEqualTo(expected);
    }

    private void status(SoftAssertions softly, String what, String status, String expected) {
        jdbc.update("UPDATE orders SET status = 'PENDING' WHERE id = ?", order);
        Reply reply = api.patch("/orders/" + order + "/status", admin, "{\"status\":" + status + "}");
        softly.assertThat(outcome(reply, "SELECT status FROM orders WHERE id = " + order))
                .as(what).isEqualTo(expected);
    }

    private void salary(SoftAssertions softly, String what, int month, String optional, String expected) {
        Reply reply = api.post("/salaries", admin,
                "{\"employeeId\":" + employee + ",\"month\":" + month + ",\"year\":2025" + optional + "}");
        softly.assertThat(outcome(reply, "SELECT CONCAT_WS(' ', IFNULL(work_days, 'null'), "
                + "IFNULL(actual_work_days, 'null'), IFNULL(leave_days, 'null'), IFNULL(overtime_hours, 'null')) "
                + "FROM salaries ORDER BY id DESC LIMIT 1")).as(what).isEqualTo(expected);
    }

    private String outcome(Reply reply, String stored) {
        String result = reply.status() + " " + JsonPath.<Integer>read(reply.body(), "$.code");
        if (reply.is2xx()) {
            return result + " " + text(stored);
        }
        // Lỗi validation: kèm thông báo từng trường
        return reply.body().contains("\"data\":")
                ? result + " " + JsonPath.<Object>read(reply.body(), "$.data")
                : result;
    }
}
