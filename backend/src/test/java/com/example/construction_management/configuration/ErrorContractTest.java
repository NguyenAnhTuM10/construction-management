package com.example.construction_management.configuration;

import com.example.construction_management.support.MySqlContainerTest;
import com.example.construction_management.support.RunningApplication;
import com.example.construction_management.support.TestData;
import com.example.construction_management.support.TestDatabase;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * AC N3: thân lỗi giống từng ký tự (trừ giá trị timestamp). Gọi qua Tomcat thật, không qua MockMvc,
 * để cả những lỗi đi vòng qua trang /error cũng được chụp lại.
 */
class ErrorContractTest extends MySqlContainerTest {

    private static final HttpClient HTTP = HttpClient.newHttpClient();

    private static RunningApplication application;
    private static String base;
    private static String admin;
    private static String keeper;

    @BeforeAll
    static void start() {
        TestDatabase database = TestDatabase.empty(MYSQL);
        application = RunningApplication.start(database, MYSQL, Startup.arguments(Startup.SECRET));
        TestData data = new TestData(new JdbcTemplate(database.dataSource()),
                application.context().getBean(PasswordEncoder.class));
        admin = application.api().token(data.account("ADMIN"));
        keeper = application.api().token(data.account("WAREHOUSE"));
        base = "http://localhost:" + application.context().getEnvironment().getProperty("local.server.port")
                + "/construction";
    }

    @AfterAll
    static void stop() {
        application.close();
    }

    @Test
    void aValidationFailureListsEveryInvalidField() {
        assertThat(send("POST", "/customers", admin, "application/json",
                "{\"name\":\"\",\"email\":\"sai\",\"phone\":\"12\",\"address\":null}"))
                .isEqualTo("400 application/json {\"success\":false,\"code\":9999,"
                + "\"message\":\"Validation failed for an argument\",\"data\":{"
                + "\"phone\":\"Số điện thoại không hợp lệ\",\"name\":\"Tên khách hàng không được để trống\","
                + "\"email\":\"Email không hợp lệ\"},\"statusCode\":400,\"timestamp\":\"*\"}");
    }

    @Test
    void malformedJsonIsRejected() {
        assertThat(send("POST", "/customers", admin, "application/json", "{\"name\":"))
                .isEqualTo("400 application/json {\"success\":false,\"code\":9006,\"message\":\"Invalid input data\","
                + "\"statusCode\":400,\"timestamp\":\"*\"}");
    }

    @Test
    void aRequestWithoutATokenIsUnauthenticated() {
        assertThat(send("GET", "/orders", null, null, null)).isEqualTo("401 application/json;charset=UTF-8 {\"success\":false,\"code\":3001,"
                + "\"message\":\"Người dùng chưa xác thực (cần đăng nhập)\",\"statusCode\":401,"
                + "\"timestamp\":\"*\"}");
        assertThat(send("GET", "/khong-co-duong-dan-nay", null, null, null)).isEqualTo("401 application/json;charset=UTF-8 {\"success\":false,\"code\":3001,"
                + "\"message\":\"Người dùng chưa xác thực (cần đăng nhập)\",\"statusCode\":401,"
                + "\"timestamp\":\"*\"}");
    }

    @Test
    void aBrokenTokenIsUnauthenticated() {
        assertThat(send("GET", "/orders", "khong.phai.token", null, null)).isEqualTo("401 application/json;charset=UTF-8 {\"success\":false,\"code\":3001,"
                + "\"message\":\"Người dùng chưa xác thực (cần đăng nhập)\",\"statusCode\":401,"
                + "\"timestamp\":\"*\"}");
    }

    @Test
    void theWrongRoleIsForbidden() {
        assertThat(send("GET", "/customers", keeper, null, null)).isEqualTo("403 application/json {\"success\":false,\"code\":3002,"
                + "\"message\":\"Người dùng không có quyền truy cập\",\"statusCode\":403,\"timestamp\":\"*\"}");
    }

    @Test
    void anUnknownPathIsNotFound() {
        assertThat(send("GET", "/khong-co-duong-dan-nay", admin, null, null)).isEqualTo("404 application/json {\"success\":false,\"code\":1000,"
                + "\"message\":\"Không tìm thấy tài nguyên\",\"statusCode\":404,\"timestamp\":\"*\"}");
    }

    @Test
    void aMissingRecordIsNotFound() {
        assertThat(send("GET", "/orders/999999999", admin, null, null)).isEqualTo("404 application/json {\"success\":false,\"code\":1000,"
                + "\"message\":\"Không tìm thấy tài nguyên\",\"statusCode\":404,\"timestamp\":\"*\"}");
    }

    @Test
    void theWrongMethodIsNotAllowed() {
        assertThat(send("DELETE", "/customers", admin, null, null)).isEqualTo("405 application/json {\"success\":false,\"code\":4005,"
                + "\"message\":\"Phương thức không được hỗ trợ\",\"statusCode\":405,\"timestamp\":\"*\"}");
    }

    @Test
    void theWrongContentTypeKeepsItsStatusAndBody() {
        assertThat(send("POST", "/customers", admin, "text/plain", "ten=a")).isEqualTo("415 application/json {\"timestamp\":\"<iso>\",\"status\":415,"
                + "\"error\":\"Unsupported Media Type\",\"path\":\"/construction/customers\"}");
    }

    @Test
    void anUnacceptableAcceptHeaderKeepsItsStatusAndBody() {
        assertThat(send("GET", "/orders", admin, null, null, "Accept", "text/plain")).isEqualTo("406 - ");
    }

    /** "trạng-thái content-type thân"; giá trị timestamp được thay bằng dấu * sau khi đã kiểm đúng dạng. */
    private static String send(String method, String path, String token, String contentType, String body,
                               String... headers) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + path))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (contentType != null) {
            request.header("Content-Type", contentType);
        }
        if (headers.length > 0) {
            request.headers(headers);
        }
        HttpResponse<String> response;
        try {
            response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException | InterruptedException e) {
            throw new AssertionError(e);
        }
        String text = response.body();
        if (text.contains("\"timestamp\":")) {
            Object timestamp = JsonPath.read(text, "$.timestamp");
            assertThat(String.valueOf(timestamp)).matches("\\d{4}-\\d{2}-\\d{2}[ T]\\d{2}:\\d{2}:\\d{2}.*");
            text = text.replaceAll("\"timestamp\":\"\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}\"", "\"timestamp\":\"*\"")
                    // Trang /error mặc định của Spring Boot: ISO-8601, mili giây, độ lệch +00:00
                    .replaceAll("\"timestamp\":\"\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}\\+00:00\"",
                            "\"timestamp\":\"<iso>\"");
        }
        return response.statusCode() + " " + response.headers().firstValue("Content-Type").orElse("-") + " " + text;
    }
}
