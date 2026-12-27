package com.example.construction_management.identity;

import com.example.construction_management.support.Account;
import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.TestData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC B1, B2, AC-1.1: chỉ ADMIN tạo được tài khoản. */
class RegistrationTest extends ApiTest {

    private static final List<String> PATH_VARIANTS =
            List.of("/auth/register/", "/auth//register", "/AUTH/register", "/auth/register.json", "/auth/register;x=1");

    @Test
    void anonymousIsUnauthorizedAndCreatesNothing() {
        long users = count("users");

        assertThat(api.post("/auth/register", null, registration("ADMIN")).status()).isEqualTo(401);
        assertThat(api.post("/auth/register", null, "{}").status()).isEqualTo(401);
        assertThat(api.post("/auth/register", null, "{khong-phai-json").status()).isEqualTo(401);
        assertThat(PATH_VARIANTS).allSatisfy(path ->
                assertThat(api.post(path, null, registration("ADMIN")).status()).as(path).isBetween(400, 499));
        assertThat(count("users")).isEqualTo(users);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SALE", "ACCOUNTANT", "WAREHOUSE", "USER"})
    void otherRolesAreForbiddenAndCreateNothing(String role) {
        String token = tokenFor(role);
        long users = count("users");

        assertThat(api.post("/auth/register", token, registration("ADMIN")).status()).isEqualTo(403);
        assertThat(api.post("/auth/register", token, "{}").status()).as("body sai").isEqualTo(403);
        assertThat(api.post("/auth/register", token, "{khong-phai-json").status()).as("JSON hỏng").isEqualTo(403);
        assertThat(PATH_VARIANTS).allSatisfy(path ->
                assertThat(api.post(path, token, registration("ADMIN")).status()).as(path).isBetween(400, 499));
        assertThat(count("users")).isEqualTo(users);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "SALE", "ACCOUNTANT", "WAREHOUSE", "USER"})
    void adminCreatesAnAccountOfEveryRoleThatCanLogIn(String role) {
        Map<String, Object> body = registration(role);

        Reply created = api.post("/auth/register", tokenFor("ADMIN"), body);

        assertThat(created.status()).as(created.toString()).isEqualTo(200);
        assertLoginRole(body, role);
    }

    @Test
    void missingRoleNameMeansUser() {
        String admin = tokenFor("ADMIN");
        for (Object blank : new Object[]{null, ""}) {
            Map<String, Object> body = registration((String) blank);

            assertThat(api.post("/auth/register", admin, body).status()).isEqualTo(200);
            assertLoginRole(body, "USER");
        }
    }

    @Test
    void roleNameIsCaseInsensitive() {
        Map<String, Object> body = registration("wareHouse");

        assertThat(api.post("/auth/register", tokenFor("ADMIN"), body).status()).isEqualTo(200);
        assertLoginRole(body, "WAREHOUSE");
    }

    @Test
    void adminCanLinkAnEmployee() {
        long employee = data.employee();
        Map<String, Object> body = registration("SALE");
        body.put("employeeId", employee);

        assertThat(api.post("/auth/register", tokenFor("ADMIN"), body).status()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT employee_id FROM users WHERE username = ?", Long.class,
                body.get("username"))).isEqualTo(employee);
    }

    @Test
    void invalidRequestsAreRejectedAndLeaveNothingBehind() {
        String admin = tokenFor("ADMIN");
        Account existing = data.account("SALE");
        Map<String, Map<String, Object>> cases = Map.of(
                "vai trò lạ", registration("SUPERUSER"),
                "trùng username", with(registration("SALE"), "username", existing.username()),
                "trùng email", with(registration("SALE"), "email", existing.username() + "@test.local"),
                "nhân viên không tồn tại", with(registration("SALE"), "employeeId", 999999),
                "nhân viên đã có tài khoản", with(registration("SALE"), "employeeId", existing.employeeId()),
                "thiếu mật khẩu", with(registration("SALE"), "password", ""));
        long users = count("users");
        long roles = count("roles");

        cases.forEach((name, body) -> assertThat(api.post("/auth/register", admin, body).status())
                .as(name).isBetween(400, 499));

        assertThat(count("users")).isEqualTo(users);
        assertThat(count("roles")).isEqualTo(roles);
        assertThat(api.loginReply(existing.username(), existing.password()).status()).isEqualTo(200);
    }

    private void assertLoginRole(Map<String, Object> body, String role) {
        String token = api.login((String) body.get("username"), (String) body.get("password")).access();
        assertThat(api.get("/auth/me", token).data().path("role").asString()).isEqualTo(role);
    }

    private static Map<String, Object> registration(String role) {
        String username = TestData.unique("moi_");
        Map<String, Object> body = new HashMap<>(Map.of(
                "username", username, "email", username + "@test.local", "password", TestData.PASSWORD));
        if (role != null) {
            body.put("roleName", role);
        }
        return body;
    }

    private static Map<String, Object> with(Map<String, Object> body, String key, Object value) {
        body.put(key, value);
        return body;
    }
}
