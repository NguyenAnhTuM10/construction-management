package com.example.construction_management.security;

import com.example.construction_management.support.Account;
import com.example.construction_management.support.ApiClient.Tokens;
import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.Dataset;
import com.example.construction_management.support.PermissionTable;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.TestData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC B9: không response nào có password hash; SALE, WAREHOUSE, USER không nhận được lương, CCCD, địa chỉ. */
class SensitiveDataLeakTest extends ApiTest {

    private static final String SALARY = "87654321";
    private static final String ID_CARD = "079288112233";
    private static final String ADDRESS = "Hẻm Bí Mật 4471";
    private static final List<String> HASHES = List.of("$2a$", "$2b$");

    @ParameterizedTest
    @ValueSource(strings = {"SALE", "WAREHOUSE", "USER"})
    void noResponseGivesTheRoleSalaryIdCardAddressOrPasswordHash(String role) {
        Dataset set = Dataset.create(data);
        // Cả nhân viên của người khác lẫn hồ sơ của chính người gọi đều mang giá trị đánh dấu
        markEmployee(set.employee(), "");
        Account actor = data.account(role);
        markEmployee(actor.employeeId(), "9");
        long task = data.task(actor.employeeId(), set.owner().id());

        Map<String, Reply> replies = readEverything(role, set, actor, task);
        Tokens tokens = api.login(actor.username(), actor.password());
        replies.put("refresh", api.refresh(tokens.refresh()));
        replies.put("PUT /user/me", api.put("/user/me", tokens.access(), Map.of("phone", "0901234567")));
        replies.put("PUT /user/me sai", api.put("/user/me", tokens.access(), Map.of("email", "sai")));
        replies.put("start", api.post("/tasks/" + task + "/start", tokens.access(), null));
        replies.put("lỗi không quyền", api.get("/salaries/" + set.salary(), tokens.access()));
        replies.put("lỗi không tìm thấy", api.get("/employees/999999", tokens.access()));

        assertNothingContains(replies, List.of(SALARY, ID_CARD, ADDRESS));
        assertNothingContains(replies, HASHES);
    }

    @Test
    void noResponseContainsAPasswordHashEvenForAdmin() {
        Dataset set = Dataset.create(data);
        Account admin = data.account("ADMIN");
        long task = data.task(admin.employeeId(), set.owner().id());

        Map<String, Reply> replies = readEverything("ADMIN", set, admin, task);
        String token = api.token(admin);
        String username = TestData.unique("hash_");
        replies.put("register", api.post("/auth/register", token,
                Map.of("username", username, "email", username + "@test.local", "password", TestData.PASSWORD)));
        replies.put("đổi vai trò", api.put("/admin/role", token,
                Map.of("userId", data.account("USER").id(), "roleName", "SALE")));
        replies.put("khóa", api.patch("/admin/users/" + data.account("USER").id() + "/lock", token,
                Map.of("locked", true)));

        assertNothingContains(replies, HASHES);
    }

    /** Đăng nhập và mọi GET mà bảng quyền cho vai trò này, với id thật. */
    private Map<String, Reply> readEverything(String role, Dataset set, Account actor, long task) {
        Map<String, Reply> replies = new LinkedHashMap<>();
        replies.put("login", api.loginReply(actor.username(), actor.password()));
        String token = api.token(actor);
        PermissionTable.rules().stream()
                .filter(rule -> rule.method().equals("GET") && rule.roles().contains(role))
                .forEach(rule -> replies.put(rule.api(), api.get(set.url(rule.path(), task, actor.id()), token)));
        return replies;
    }

    private void markEmployee(long employeeId, String suffix) {
        jdbc.update("UPDATE employees SET base_salary = ?, id_card = ?, address = ? WHERE id = ?",
                new BigDecimal(SALARY), ID_CARD + suffix, ADDRESS + suffix, employeeId);
    }

    private static void assertNothingContains(Map<String, Reply> replies, List<String> secrets) {
        List<String> leaks = new ArrayList<>();
        replies.forEach((api, reply) -> secrets.stream()
                .filter(secret -> reply.body().contains(secret))
                .forEach(secret -> leaks.add(api + " lộ " + secret + ": " + reply)));
        assertThat(leaks).isEmpty();
    }
}
