package com.example.construction_management.identity;

import com.example.construction_management.support.Account;
import com.example.construction_management.support.ApiClient.Tokens;
import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.Reply;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC B5, B6: khóa, đổi vai trò và xóa có hiệu lực ngay ở lần gọi kế. */
class LockRoleAndDeletionTest extends ApiTest {

    @Test
    void lockingBlocksLoginRefreshAndTheCurrentTokenUntilUnlocked() {
        String admin = tokenFor("ADMIN");
        Account account = data.account("SALE");
        Tokens tokens = api.login(account.username(), account.password());

        assertThat(lock(admin, account, true).status()).isEqualTo(200);

        Reply login = api.loginReply(account.username(), account.password());
        assertThat(login.status()).as(login.toString()).isEqualTo(403);
        assertThat(login.json().path("message").asString()).containsIgnoringCase("khóa");
        assertThat(api.get("/auth/me", tokens.access()).status()).isEqualTo(401);
        assertThat(api.get("/customers", tokens.access()).status()).isEqualTo(401);
        assertThat(api.refresh(tokens.refresh()).status()).isEqualTo(401);

        assertThat(lock(admin, account, false).status()).isEqualTo(200);

        assertThat(api.get("/customers", api.token(account)).status()).isEqualTo(200);
        assertThat(api.refresh(tokens.refresh()).status()).as("refresh token cũ không sống lại").isEqualTo(401);
    }

    @Test
    void aRoleChangeAppliesToTheTokenAlreadyIssued() {
        String admin = tokenFor("ADMIN");
        Account account = data.account("SALE");
        String token = api.token(account);
        assertThat(api.get("/customers", token).status()).isEqualTo(200);
        assertThat(api.get("/suppliers", token).status()).isEqualTo(403);

        Reply changed = api.put("/admin/role", admin, Map.of("userId", account.id(), "roleName", "WAREHOUSE"));

        assertThat(changed.status()).as(changed.toString()).isEqualTo(200);
        assertThat(api.get("/customers", token).status()).isEqualTo(403);
        assertThat(api.get("/suppliers", token).status()).isEqualTo(200);
    }

    @Test
    void aDeletedAccountCanNoLongerUseItsTokens() {
        String admin = tokenFor("ADMIN");
        Account account = data.account("SALE");
        Tokens tokens = api.login(account.username(), account.password());

        Reply deleted = api.delete("/admin/users/" + account.id(), admin);

        assertThat(deleted.status()).as(deleted.toString()).isEqualTo(200);
        assertThat(api.get("/auth/me", tokens.access()).status()).isEqualTo(401);
        assertThat(api.get("/tasks/my-tasks", tokens.access()).status()).isEqualTo(401);
        assertThat(api.refresh(tokens.refresh()).status()).isEqualTo(401);
        assertThat(api.loginReply(account.username(), account.password()).status()).isEqualTo(401);
    }

    private Reply lock(String admin, Account account, boolean locked) {
        return api.patch("/admin/users/" + account.id() + "/lock", admin, Map.of("locked", locked));
    }

    @Test
    void aTokenOfADeletedAccountDoesNotOpenANewAccountWithTheSameName() {
        Account account = data.account("SALE");
        String oldToken = api.token(account);
        String admin = tokenFor("ADMIN");
        assertThat(api.delete("/admin/users/" + account.id(), admin).status()).isEqualTo(200);

        Reply recreated = api.post("/auth/register", admin, Map.of("username", account.username(),
                "email", account.username() + "@moi.local", "password", "Mat-khau-nguoi-moi", "roleName", "ADMIN"));

        assertThat(recreated.status()).as(recreated.toString()).isEqualTo(200);
        assertThat(api.get("/auth/me", oldToken).status()).isEqualTo(401);
    }
}
