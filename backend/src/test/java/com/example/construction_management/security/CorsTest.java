package com.example.construction_management.security;

import com.example.construction_management.support.ApiTest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;

/** AC C6 ở profile dev: origin so khớp chính xác; 401 và 403 vẫn có header. */
class CorsTest extends ApiTest {

    @ParameterizedTest
    @ValueSource(strings = {"http://localhost:5173", "http://localhost:3000"})
    void anAllowedOriginPassesPreflightAndSeesItsHeaderOn401And403(String origin) {
        MockHttpServletResponse preflight = preflight(origin);
        assertThat(preflight.getStatus()).isEqualTo(200);
        assertThat(allowedOrigin(preflight)).isEqualTo(origin);

        MockHttpServletResponse anonymous = from(origin, get(URI.create("/customers")));
        assertThat(anonymous.getStatus()).isEqualTo(401);
        assertThat(allowedOrigin(anonymous)).isEqualTo(origin);

        MockHttpServletResponse forbidden = from(origin, get(URI.create("/customers"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenFor("USER")));
        assertThat(forbidden.getStatus()).isEqualTo(403);
        assertThat(allowedOrigin(forbidden)).isEqualTo(origin);
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://evil.example", "http://localhost:5174", "https://localhost:5173",
            "http://localhost:5173.evil.example", "http://localhost", "null"})
    void anyOtherOriginGetsNoPermission(String origin) {
        assertThat(allowedOrigin(preflight(origin))).isNull();
        assertThat(allowedOrigin(from(origin, get(URI.create("/customers"))))).isNull();
    }

    private MockHttpServletResponse preflight(String origin) {
        return from(origin, options(URI.create("/customers"))
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"));
    }

    private MockHttpServletResponse from(String origin, MockHttpServletRequestBuilder request) {
        return api.send(request.header(HttpHeaders.ORIGIN, origin));
    }

    private static String allowedOrigin(MockHttpServletResponse response) {
        return response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
    }
}
