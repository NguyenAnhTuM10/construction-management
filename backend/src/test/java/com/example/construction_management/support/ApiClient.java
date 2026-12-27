package com.example.construction_management.support;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Gọi API qua chuỗi bảo mật thật, bằng token lấy từ đăng nhập thật. */
public final class ApiClient {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final MockMvc mvc;

    public ApiClient(MockMvc mvc) {
        this.mvc = mvc;
    }

    public record Tokens(String access, String refresh) {
    }

    public Reply loginReply(String username, String password) {
        return post("/auth/login", null, Map.of("username", username, "password", password));
    }

    public Tokens login(String username, String password) {
        Reply reply = loginReply(username, password);
        assertThat(reply.status()).as("đăng nhập %s: %s", username, reply).isEqualTo(200);
        return new Tokens(reply.data().path("accessToken").asText(), reply.data().path("refreshToken").asText());
    }

    public String token(Account account) {
        return login(account.username(), account.password()).access();
    }

    public Reply refresh(String refreshToken) {
        return post("/auth/refresh", null, Map.of("refreshToken", refreshToken));
    }

    public Reply logout(String refreshToken) {
        return post("/auth/logout", null, Map.of("refreshToken", refreshToken));
    }

    public Reply get(String path, String token) {
        return call(HttpMethod.GET, path, token, null);
    }

    public Reply post(String path, String token, Object body) {
        return call(HttpMethod.POST, path, token, body);
    }

    public Reply put(String path, String token, Object body) {
        return call(HttpMethod.PUT, path, token, body);
    }

    public Reply patch(String path, String token, Object body) {
        return call(HttpMethod.PATCH, path, token, body);
    }

    public Reply delete(String path, String token) {
        return call(HttpMethod.DELETE, path, token, null);
    }

    /** {@code token} null là chưa đăng nhập; {@code body} là chuỗi thì gửi nguyên văn, còn lại đổi sang JSON. */
    public Reply call(HttpMethod method, String path, String token, Object body) {
        MockHttpServletRequestBuilder builder = request(method, URI.create(path));
        if (token != null) {
            builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(text(body));
        }
        MockHttpServletResponse response = send(builder);
        return new Reply(response.getStatus(), new String(response.getContentAsByteArray(), StandardCharsets.UTF_8));
    }

    public MockHttpServletResponse send(MockHttpServletRequestBuilder builder) {
        try {
            return mvc.perform(builder).andReturn().getResponse();
        } catch (Exception e) {
            throw new AssertionError("Request ném lỗi ra ngoài ứng dụng", e);
        }
    }

    private static String text(Object body) {
        try {
            return body instanceof String raw ? raw : JSON.writeValueAsString(body);
        } catch (JsonProcessingException e) {
            throw new AssertionError(e);
        }
    }
}
