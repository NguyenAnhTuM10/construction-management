package com.example.construction_management.identity;

import com.example.construction_management.entity.Order;
import com.example.construction_management.entity.Task;
import com.example.construction_management.enums.OrderStatus;
import com.example.construction_management.identity.domain.User;
import com.example.construction_management.identity.domain.UserRepository;
import com.example.construction_management.repository.OrderRepository;
import com.example.construction_management.repository.TaskRepository;
import com.example.construction_management.support.Account;
import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.Reply;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;

/** Hai thay đổi cùng lúc không được ghi đè nhau: ADMIN đã khóa, đổi quyền hay chuyển việc thì phải còn hiệu lực. */
class ConcurrentChangeTest extends ApiTest {

    @Autowired
    private UserRepository users;

    @Autowired
    private TaskRepository tasks;

    @Autowired
    private OrderRepository orders;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void changingAPasswordDoesNotUndoALockOrARoleChangeMadeMeanwhile() {
        Account account = data.account("SALE");

        inTransaction(() -> {
            User user = users.findById(account.id()).orElseThrow();
            onAnotherConnection("UPDATE users SET locked = 1, role_id = ? WHERE id = ?",
                    data.roleId("USER"), account.id());
            user.setPassword("mat-khau-moi-da-bam");
        });

        assertThat(roleOf(account.id())).isEqualTo("USER");
        assertThat(jdbc.queryForObject("SELECT locked + 0 FROM users WHERE id = ?", Integer.class, account.id()))
                .as("vẫn bị khóa").isEqualTo(1);
    }

    @Test
    void submittingATaskDoesNotTakeItBackFromTheNewOwner() {
        Account oldOwner = data.account("SALE");
        Account newOwner = data.account("SALE");
        long taskId = data.task(oldOwner.employeeId(), data.account("ADMIN").id());

        inTransaction(() -> {
            Task task = tasks.findById(taskId).orElseThrow();
            onAnotherConnection("UPDATE tasks SET assigned_to = ? WHERE id = ?", newOwner.employeeId(), taskId);
            task.setProgress(50);
        });

        assertThat(jdbc.queryForObject("SELECT assigned_to FROM tasks WHERE id = ?", Long.class, taskId))
                .isEqualTo(newOwner.employeeId());
    }

    @Test
    void editingAnOrderDoesNotEraseMoneyCollectedMeanwhile() {
        long product = data.product(data.category());
        long orderId = data.order(data.customer(), data.employee(), product, "PENDING", 4000, 0L, 4000L);

        inTransaction(() -> {
            Order order = orders.findById(orderId).orElseThrow();
            onAnotherConnection("UPDATE orders SET paid_amount = 1000 WHERE id = ?", orderId);
            order.setStatus(OrderStatus.CONFIRMED);
        });

        assertThat(jdbc.queryForObject("SELECT paid_amount FROM orders WHERE id = ?", Long.class, orderId))
                .isEqualTo(1000);
    }

    @Test
    void aLoginRacingAPasswordResetNeverKeepsAUsableRefreshToken() {
        String admin = tokenFor("ADMIN");
        for (int round = 1; round <= 12; round++) {
            Account account = data.account("SALE");
            CompletableFuture<Reply> login = CompletableFuture.supplyAsync(
                    () -> api.loginReply(account.username(), account.password()));
            CompletableFuture<Reply> reset = CompletableFuture.supplyAsync(
                    () -> api.post("/admin/users/" + account.id() + "/reset-password", admin,
                            Map.of("newPassword", "Mat-khau-moi-1")));

            assertThat(reset.join().status()).as("đặt lại mật khẩu, lượt %d: %s", round, reset.join()).isEqualTo(200);
            Reply loggedIn = login.join();
            if (loggedIn.status() == 200) {
                String refreshToken = loggedIn.data().path("refreshToken").asString();
                assertThat(api.refresh(refreshToken).status()).as("lượt %d", round).isEqualTo(401);
            }
        }
    }

    private void inTransaction(Runnable work) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> work.run());
    }

    /** Luồng khác thì dùng kết nối khác, nên thay đổi được commit ngay giữa chừng transaction đang mở. */
    private void onAnotherConnection(String sql, Object... args) {
        CompletableFuture.runAsync(() -> jdbc.update(sql, args)).join();
    }
}
