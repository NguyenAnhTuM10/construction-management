package com.example.construction_management.identity;

import com.example.construction_management.support.Account;
import com.example.construction_management.support.ApiClient.Tokens;
import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.Reply;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC B7: đặt lại và tự đổi mật khẩu. */
class PasswordTest extends ApiTest {

    private static final String NEW_PASSWORD = "Mat-khau-moi-3377";

    @Test
    void adminResetReplacesThePasswordAndRevokesTheRefreshToken() {
        Account account = data.account("SALE");
        Tokens tokens = api.login(account.username(), account.password());

        Reply reset = api.post("/admin/users/" + account.id() + "/reset-password", tokenFor("ADMIN"),
                Map.of("newPassword", NEW_PASSWORD));

        assertThat(reset.status()).as(reset.toString()).isEqualTo(200);
        assertPasswordReplaced(account, tokens);
    }

    @Test
    void changingOwnPasswordReplacesItAndRevokesTheRefreshToken() {
        Account account = data.account("USER");
        Tokens tokens = api.login(account.username(), account.password());

        Reply changed = changePassword(tokens.access(), account.password(), NEW_PASSWORD, NEW_PASSWORD);

        assertThat(changed.status()).as(changed.toString()).isEqualTo(200);
        assertPasswordReplaced(account, tokens);
    }

    @Test
    void aWrongOldPasswordOrAMismatchedConfirmationChangesNothing() {
        Account account = data.account("USER");
        Tokens tokens = api.login(account.username(), account.password());

        assertThat(changePassword(tokens.access(), "sai-mat-khau-cu", NEW_PASSWORD, NEW_PASSWORD).status())
                .isBetween(400, 499);
        assertThat(changePassword(tokens.access(), account.password(), NEW_PASSWORD, "khac-" + NEW_PASSWORD).status())
                .isBetween(400, 499);

        assertThat(api.refresh(tokens.refresh()).status()).isEqualTo(200);
        assertThat(api.loginReply(account.username(), account.password()).status()).isEqualTo(200);
    }

    private Reply changePassword(String token, String oldPassword, String newPassword, String confirmation) {
        return api.post("/user/me/change-password", token, Map.of(
                "oldPassword", oldPassword, "newPassword", newPassword, "confirmPassword", confirmation));
    }

    private void assertPasswordReplaced(Account account, Tokens tokensBefore) {
        assertThat(api.refresh(tokensBefore.refresh()).status()).as("refresh token cũ").isEqualTo(401);
        assertThat(api.loginReply(account.username(), account.password()).status()).as("mật khẩu cũ").isEqualTo(401);
        assertThat(api.loginReply(account.username(), NEW_PASSWORD).status()).as("mật khẩu mới").isEqualTo(200);
    }
}
