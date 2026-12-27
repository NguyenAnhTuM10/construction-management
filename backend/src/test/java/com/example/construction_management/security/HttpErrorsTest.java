package com.example.construction_management.security;

import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.Reply;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import static org.assertj.core.api.Assertions.assertThat;

/** AC D3 và phần "HTTP" của hợp đồng: request sai cho mã đúng, không lộ stack trace. */
class HttpErrorsTest extends ApiTest {

    @Test
    void anUnknownPathIs404WhenLoggedInAnd401Otherwise() {
        assertError(api.get("/khong-co-duong-nay", tokenFor("ADMIN")), 404);
        assertError(api.get("/khong-co-duong-nay", null), 401);
    }

    @Test
    void anUnsupportedMethodIs405() {
        assertError(api.call(HttpMethod.PATCH, "/categories", tokenFor("ADMIN"), "{}"), 405);
    }

    @Test
    void malformedInputIs400() {
        String admin = tokenFor("ADMIN");

        assertError(api.post("/customers", admin, "{khong-phai-json"), 400);
        assertError(api.get("/salaries/period?month=3", admin), 400);
        assertError(api.get("/orders/abc", admin), 400);
        assertError(api.get("/orders/status/KHONG_CO", admin), 400);
    }

    private static void assertError(Reply reply, int status) {
        assertThat(reply.status()).as(reply.toString()).isEqualTo(status);
        assertThat(reply.body()).doesNotContain("\tat ", "stackTrace", "com.example", "org.springframework");
    }
}
