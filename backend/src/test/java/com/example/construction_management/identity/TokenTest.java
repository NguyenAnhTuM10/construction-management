package com.example.construction_management.identity;

import com.example.construction_management.support.Account;
import com.example.construction_management.support.ApiClient.Tokens;
import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.Jwt;
import com.example.construction_management.support.Reply;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** AC B3, B4: đăng nhập, token sai thì 401, làm mới và đăng xuất. */
class TokenTest extends ApiTest {

    @Autowired
    private Environment environment;

    @Test
    void wrongPasswordAndUnknownUserAreUnauthorized() {
        Account account = data.account("SALE");

        assertUnauthorized(api.loginReply(account.username(), "sai-mat-khau"), "sai mật khẩu");
        assertUnauthorized(api.loginReply("khong_co_nguoi_nay", account.password()), "sai tên");
    }

    @Test
    void anyBrokenOrForgedTokenIsUnauthorized() {
        Tokens tokens = loginNewAccount();
        String secret = environment.getProperty("app.jwt.secret");
        assertThat(secret).as("thuộc tính app.jwt.secret").isNotBlank();
        Jwt jwt = Jwt.of(tokens.access(), secret);
        assertThat(api.get("/auth/me", jwt.resigned()).status()).as("đối chứng: token ký lại đúng khóa").isEqualTo(200);

        Map<String, String> bad = new LinkedHashMap<>();
        bad.put("không có token", null);
        bad.put("chuỗi bậy", "abc.def.ghi");
        bad.put("không phải JWT", "xin-chao");
        bad.put("chữ ký bị sửa", tokens.access().substring(0, tokens.access().lastIndexOf('.') + 1) + "AAAA");
        bad.put("hết hạn", jwt.expired());
        bad.put("ký bằng khóa khác", jwt.signedWithAnotherKey());
        bad.put("alg=none", jwt.unsigned());
        bad.put("refresh token đặt vào Bearer", tokens.refresh());

        bad.forEach((name, token) -> assertUnauthorized(api.get("/auth/me", token), name));
    }

    @Test
    void basicCredentialsAreNotAccepted() {
        Account account = data.account("ADMIN");

        MockHttpServletResponse response = api.send(get(URI.create("/auth/me"))
                .header(HttpHeaders.AUTHORIZATION, "Basic " + HttpHeaders.encodeBasicAuth(
                        account.username(), account.password(), null)));

        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    void aBadTokenDoesNotBlockTheLoginItself() {
        Account account = data.account("SALE");

        Reply reply = api.post("/auth/login", "token-cu-da-hong",
                Map.of("username", account.username(), "password", account.password()));

        assertThat(reply.status()).isEqualTo(200);
    }

    @Test
    void authMeAndUserMeReturnTheSameUser() {
        String token = tokenFor("SALE");

        assertThat(api.get("/auth/me", token).data()).isEqualTo(api.get("/user/me", token).data());
        assertThat(Reply.keys(api.get("/auth/me", token).data())).containsExactlyInAnyOrder(
                "id", "username", "email", "role", "employeeId", "employeeName", "departmentName", "locked");
    }

    @Test
    void refreshIssuesANewPairAndTheOldRefreshTokenStopsWorking() {
        Tokens first = loginNewAccount();

        Reply refreshed = api.refresh(first.refresh());

        assertThat(refreshed.status()).as(refreshed.toString()).isEqualTo(200);
        String newRefresh = refreshed.data().path("refreshToken").asString();
        assertThat(newRefresh).isNotBlank().isNotEqualTo(first.refresh());
        assertThat(api.get("/auth/me", refreshed.data().path("accessToken").asString()).status()).isEqualTo(200);
        assertUnauthorized(api.refresh(first.refresh()), "dùng lại refresh token cũ");
        assertThat(api.refresh(newRefresh).status()).isEqualTo(200);
    }

    @Test
    void accessTokenCannotBeUsedToRefresh() {
        Tokens tokens = loginNewAccount();

        assertUnauthorized(api.refresh(tokens.access()), "access token ở /auth/refresh");
        assertUnauthorized(api.refresh("khong-phai-token"), "chuỗi bậy ở /auth/refresh");
    }

    @Test
    void logoutRevokesTheRefreshTokenAndIsRepeatable() {
        Tokens tokens = loginNewAccount();

        assertThat(api.logout(tokens.refresh()).status()).isEqualTo(200);

        assertUnauthorized(api.refresh(tokens.refresh()), "refresh sau khi đăng xuất");
        assertThat(api.logout(tokens.refresh()).status()).as("đăng xuất lần hai").isEqualTo(200);
        assertThat(api.logout("token-la").status()).as("token lạ").isEqualTo(200);
    }

    private Tokens loginNewAccount() {
        Account account = data.account("SALE");
        return api.login(account.username(), account.password());
    }

    private static void assertUnauthorized(Reply reply, String name) {
        assertThat(reply.status()).as("%s: %s", name, reply).isEqualTo(401);
        assertThat(reply.json().path("success").asBoolean(true)).as(name).isFalse();
        assertThat(Reply.keys(reply.json())).as(name).contains("code", "message", "statusCode");
        assertThat(reply.json().path("statusCode").asInt()).as(name).isEqualTo(401);
    }
}
