package com.example.construction_management.identity;

import com.example.construction_management.support.Account;
import com.example.construction_management.support.ApiClient.Tokens;
import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.TestData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC B10: log không có mật khẩu, token, CCCD. */
@ExtendWith(OutputCaptureExtension.class)
class SecretsInLogTest extends ApiTest {

    @Test
    void noPasswordTokenOrIdCardIsEverLogged(CapturedOutput output) {
        List<String> secrets = new ArrayList<>(List.of(
                "Pw-dang-ky-51873", "Pw-dat-lai-64291", "Pw-tu-doi-77015", "Pw-sai-90342", "Pw-qua-ngan",
                "079199887766", TestData.PASSWORD));
        String admin = tokenFor("ADMIN");
        secrets.add(admin);

        String username = TestData.unique("log_");
        Map<String, Object> registration = Map.of("username", username, "email", username + "@test.local",
                "password", "Pw-dang-ky-51873", "roleName", "SALE");
        assertOk(api.post("/auth/register", admin, registration));
        assertThat(api.post("/auth/register", admin,
                Map.of("username", "x", "email", "sai", "password", "Pw-qua-ngan")).status()).isEqualTo(400);
        api.loginReply(username, "Pw-sai-90342");
        Tokens first = api.login(username, "Pw-dang-ky-51873");
        Reply refreshed = api.refresh(first.refresh());
        assertOk(refreshed);
        secrets.addAll(List.of(first.access(), first.refresh(), refreshed.data().path("accessToken").asString(),
                refreshed.data().path("refreshToken").asString()));

        long userId = jdbc.queryForObject("SELECT id FROM users WHERE username = ?", Long.class, username);
        assertOk(api.post("/admin/users/" + userId + "/reset-password", admin,
                Map.of("newPassword", "Pw-dat-lai-64291")));
        Tokens second = api.login(username, "Pw-dat-lai-64291");
        assertOk(api.post("/user/me/change-password", second.access(), Map.of("oldPassword", "Pw-dat-lai-64291",
                "newPassword", "Pw-tu-doi-77015", "confirmPassword", "Pw-tu-doi-77015")));
        api.logout(second.refresh());
        secrets.addAll(List.of(second.access(), second.refresh()));

        Reply employee = api.post("/employees", admin, Map.of("name", "Người Ghi Log", "idCard", "079199887766",
                "departmentId", data.department(), "baseSalary", 1000000, "startDate", "2024-01-02"));
        assertOk(employee);

        Account account = data.account("USER");
        api.get("/auth/me", api.token(account));

        assertThat(secrets).allSatisfy(secret -> assertThat(output.getAll()).doesNotContain(secret));
        assertThat(output.getAll()).as("password hash").doesNotContain("$2a$10$").doesNotContain("$2b$10$");
    }

    /** MySQL kèm giá trị bị trùng trong thông báo lỗi; Hibernate ghi nó ra log bằng một logger đổi tên theo phiên bản. */
    @Test
    void aValueRejectedAsDuplicateIsNeverLogged(CapturedOutput output) {
        String admin = tokenFor("ADMIN");
        String taken = TestData.unique("TRUNG_");
        jdbc.update("UPDATE warehouses SET code = ? WHERE id = ?", taken, data.warehouse());

        Reply reply = api.put("/warehouses/" + data.warehouse(), admin, Map.of("code", taken, "name", "Kho trùng mã"));

        assertThat(reply.status()).as("%s", reply).isEqualTo(409);
        assertThat(output.getAll()).contains("DataIntegrityViolationException").doesNotContain(taken);
    }

    private static void assertOk(Reply reply) {
        assertThat(reply.is2xx()).as(reply.toString()).isTrue();
    }
}
