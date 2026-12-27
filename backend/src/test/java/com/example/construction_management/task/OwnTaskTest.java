package com.example.construction_management.task;

import com.example.construction_management.support.Account;
import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.Reply;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC D7, D8: chỉ làm được việc của mình. */
class OwnTaskTest extends ApiTest {

    private Account admin;
    private Account assignee;
    private long task;

    @BeforeEach
    void assignATask() {
        admin = data.account("ADMIN");
        assignee = data.account("USER");
        task = data.task(assignee.employeeId(), admin.id());
    }

    @ParameterizedTest
    @ValueSource(strings = {"SALE", "ACCOUNTANT", "WAREHOUSE", "USER"})
    void someoneElsesTaskIsForbiddenAndUnchanged(String role) {
        assertForbidden(tokenFor(role));
    }

    @Test
    void anAccountWithoutEmployeeCannotTouchATask() {
        assertForbidden(api.token(data.accountWithoutEmployee("USER")));
    }

    @Test
    void theAssigneeViewsStartsAndSubmits() {
        assertWorksOn(api.token(assignee));
    }

    @Test
    void adminViewsStartsAndSubmitsAnyTask() {
        assertWorksOn(api.token(admin));
    }

    @Test
    void reassigningATaskTakesItAwayFromTheFormerAssignee() {
        Account next = data.account("USER");
        String former = api.token(assignee);
        assertThat(api.get(path(), former).status()).isEqualTo(200);

        Reply moved = api.put(path(), api.token(admin), Map.of("assignedTo", next.employeeId()));

        assertThat(moved.status()).as(moved.toString()).isEqualTo(200);
        assertForbidden(former);
        assertThat(api.get(path(), api.token(next)).status()).isEqualTo(200);
    }

    @Test
    void myTasksListsOnlyOwnTasks() {
        Account other = data.account("USER");
        long otherTask = data.task(other.employeeId(), admin.id());

        List<Long> mine = api.get("/tasks/my-tasks", api.token(assignee)).data().findValues("id").stream()
                .map(id -> id.asLong()).toList();

        assertThat(mine).contains(task).doesNotContain(otherTask);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "SALE", "ACCOUNTANT", "WAREHOUSE", "USER"})
    void anAccountWithoutEmployeeHasAnEmptyTaskList(String role) {
        String token = api.token(data.accountWithoutEmployee(role));

        for (String path : List.of("/tasks/my-tasks", "/tasks/my-tasks/status/TODO")) {
            Reply reply = api.get(path, token);
            assertThat(reply.status()).as("%s %s", path, reply).isEqualTo(200);
            assertThat(reply.data().isArray()).isTrue();
            assertThat(reply.data()).isEmpty();
        }
    }

    @ParameterizedTest
    @CsvSource({"TODO,50", "CANCELLED,50", "KHONG_CO,50", "IN_PROGRESS,-1", "IN_PROGRESS,101", "REVIEW,1000"})
    void anInvalidResultIsRejectedAndTheTaskUnchanged(String status, int progress) {
        Map<String, Object> before = row();

        Reply reply = submit(api.token(assignee), status, progress);

        assertThat(reply.status()).as(reply.toString()).isEqualTo(400);
        assertThat(row()).isEqualTo(before);
    }

    @ParameterizedTest
    @CsvSource({"IN_PROGRESS,0", "REVIEW,100", "COMPLETED,100"})
    void theBoundaryValuesAreAccepted(String status, int progress) {
        Reply reply = submit(api.token(assignee), status, progress);

        assertThat(reply.status()).as(reply.toString()).isEqualTo(200);
    }

    private void assertForbidden(String token) {
        Map<String, Object> before = row();

        assertThat(api.get(path(), token).status()).as("xem").isEqualTo(403);
        assertThat(api.post(path() + "/start", token, null).status()).as("bắt đầu").isEqualTo(403);
        assertThat(submit(token, "COMPLETED", 100).status()).as("nộp kết quả").isEqualTo(403);
        assertThat(row()).isEqualTo(before);
    }

    private void assertWorksOn(String token) {
        assertThat(api.get(path(), token).status()).isEqualTo(200);
        Reply started = api.post(path() + "/start", token, null);
        assertThat(started.status()).as(started.toString()).isEqualTo(200);
        Reply submitted = submit(token, "REVIEW", 80);
        assertThat(submitted.status()).as(submitted.toString()).isEqualTo(200);
        assertThat(row()).containsEntry("status", "REVIEW").containsEntry("progress", 80);
    }

    private Reply submit(String token, String status, int progress) {
        return api.post(path() + "/submit-result", token,
                Map.of("result", "đã làm", "status", status, "progress", progress));
    }

    private String path() {
        return "/tasks/" + task;
    }

    private Map<String, Object> row() {
        return jdbc.queryForMap("SELECT status, progress, result, assigned_to FROM tasks WHERE id = ?", task);
    }
}
