package com.example.construction_management.identity.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.Arrays;
import java.util.List;

/** Danh sách origin được gọi API từ trình duyệt, cách nhau bằng dấu phẩy. */
@ConfigurationProperties("app.cors")
public record CorsProperties(@DefaultValue("") String allowedOrigins) {

    public List<String> origins() {
        List<String> origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::strip)
                .filter(origin -> !origin.isEmpty())
                .toList();
        if (origins.stream().anyMatch(origin -> origin.contains("*"))) {
            throw new IllegalStateException("CORS_ALLOWED_ORIGINS không được chứa '*': ghi rõ từng origin");
        }
        return origins;
    }
}
