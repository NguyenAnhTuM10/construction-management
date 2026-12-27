package com.example.construction_management.configuration;

import com.example.construction_management.support.RunningApplication;
import com.example.construction_management.support.TestDatabase;
import org.springframework.http.HttpHeaders;

import java.net.URI;
import java.util.List;
import java.util.stream.Collectors;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;

/** Phần dùng chung của test khởi động. Tham số mang đúng tên biến môi trường trong hợp đồng. */
final class Startup {

    static final String SECRET = "JWT_SECRET=khoa-cho-test-cau-hinh-dai-hon-32-byte-0123456789";

    private Startup() {
    }

    static String[] arguments(String... variables) {
        return List.of(variables).stream().map(variable -> "--" + variable).toArray(String[]::new);
    }

    /** Header mà ứng dụng trả cho preflight từ origin này; null là không cho phép. */
    static String allowedOrigin(RunningApplication application, String origin) {
        return application.api().send(options(URI.create("/auth/login"))
                        .header(HttpHeaders.ORIGIN, origin)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
    }

    static String warnings(String output) {
        return output.lines().filter(line -> line.contains(" WARN ")).collect(Collectors.joining("\n"));
    }
}
