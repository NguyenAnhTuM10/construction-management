package com.example.construction_management.identity;

import com.example.construction_management.support.Account;
import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.Dataset;
import com.example.construction_management.support.Reply;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/** AC B8: ADMIN cuối cùng, giới hạn của hồ sơ cá nhân, và xóa tài khoản đã để lại dấu vết. */
class AccountProtectionTest extends ApiTest {

    @Nested
    class LastAdministrator {

        private List<Long> otherAdmins = List.of();

        @AfterEach
        void restoreOtherAdmins() {
            otherAdmins.forEach(id -> jdbc.update("UPDATE users SET role_id = ? WHERE id = ?",
                    data.roleId("ADMIN"), id));
        }

        @Test
        void theLastAdminCannotBeDemoted() {
            Account only = data.account("ADMIN");
            demoteEveryAdminExcept(only);

            Reply reply = demote(api.token(only), only);

            assertThat(reply.status()).as(reply.toString()).isEqualTo(409);
            assertThat(roleOf(only.id())).isEqualTo("ADMIN");
        }

        @Test
        void oneOfTwoAdminsCanBeDemoted() {
            Account first = data.account("ADMIN");
            Account second = data.account("ADMIN");
            demoteEveryAdminExcept(first, second);

            assertThat(demote(api.token(first), second).status()).isEqualTo(200);
            assertThat(roleOf(second.id())).isEqualTo("USER");
        }

        @Test
        void twoAdminsDemotingEachOtherAtOnceNeverLeaveTheSystemWithoutOne() throws Exception {
            Account first = data.account("ADMIN");
            Account second = data.account("ADMIN");
            demoteEveryAdminExcept(first, second);
            String firstToken = api.token(first);
            String secondToken = api.token(second);

            ExecutorService pool = Executors.newFixedThreadPool(2);
            try {
                for (int round = 1; round <= 15; round++) {
                    jdbc.update("UPDATE users SET role_id = ? WHERE id IN (?, ?)",
                            data.roleId("ADMIN"), first.id(), second.id());
                    CyclicBarrier start = new CyclicBarrier(2);
                    List<Future<Reply>> replies = pool.invokeAll(List.of(
                            atTheSameTime(start, firstToken, second), atTheSameTime(start, secondToken, first)));
                    List<Reply> results = new ArrayList<>();
                    for (Future<Reply> reply : replies) {
                        results.add(reply.get());
                    }

                    assertThat(List.of(roleOf(first.id()), roleOf(second.id())))
                            .as("lượt %d: %s", round, results).contains("ADMIN");
                }
            } finally {
                pool.shutdownNow();
            }
        }

        private Callable<Reply> atTheSameTime(CyclicBarrier start, String token, Account target) {
            return () -> {
                start.await();
                return demote(token, target);
            };
        }

        private void demoteEveryAdminExcept(Account... keep) {
            List<Long> kept = List.of(keep).stream().map(Account::id).toList();
            otherAdmins = jdbc.queryForList("SELECT id FROM users WHERE role_id = ?", Long.class, data.roleId("ADMIN"))
                    .stream().filter(id -> !kept.contains(id)).toList();
            otherAdmins.forEach(id -> jdbc.update("UPDATE users SET role_id = ? WHERE id = ?",
                    data.roleId("USER"), id));
        }

        private Reply demote(String token, Account target) {
            return api.put("/admin/role", token, Map.of("userId", target.id(), "roleName", "USER"));
        }
    }

    @Test
    void theOwnProfileCannotChangeRoleEmployeeOrLock() {
        Account account = data.account("USER");
        long otherEmployee = data.employee();

        Reply reply = api.put("/user/me", api.token(account), Map.of(
                "phone", "0901234567", "role", "ADMIN", "roleName", "ADMIN", "roleId", data.roleId("ADMIN"),
                "employeeId", otherEmployee, "locked", true));

        assertThat(reply.status()).as(reply.toString()).isIn(200, 400);
        assertThat(roleOf(account.id())).isEqualTo("USER");
        assertThat(jdbc.queryForObject("SELECT employee_id FROM users WHERE id = ?", Long.class, account.id()))
                .isEqualTo(account.employeeId());
        assertThat(api.loginReply(account.username(), account.password()).status()).isEqualTo(200);
    }

    @ParameterizedTest
    @ValueSource(strings = {"phiếu kho", "thanh toán", "bảng lương", "giao việc"})
    void anAccountThatLeftRecordsCannotBeDeleted(String record) {
        Dataset set = Dataset.create(data);
        Account author = data.account("ADMIN");
        switch (record) {
            case "phiếu kho" -> data.transaction(set.warehouse(), set.product(), set.supplier(), author.id());
            case "thanh toán" -> data.payment(set.order(), set.customer(), author.id());
            case "bảng lương" -> data.salary(data.employee(), author.id());
            default -> data.task(set.employee(), author.id());
        }
        // ADMIN không xóa được theo quy tắc cũ, nên hạ quyền trước khi xóa
        jdbc.update("UPDATE users SET role_id = ? WHERE id = ?", data.roleId("USER"), author.id());

        Reply reply = api.delete("/admin/users/" + author.id(), tokenFor("ADMIN"));

        assertThat(reply.status()).as(reply.toString()).isEqualTo(409);
        assertThat(reply.json().path("message").asString()).containsIgnoringCase("khóa");
        assertThat(roleOf(author.id())).as("tài khoản còn nguyên").isEqualTo("USER");
    }
}
