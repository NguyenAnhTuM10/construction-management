package com.example.construction_management.support;

import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

/** Bảng quyền đã duyệt, đọc từ {@code permissions.csv}. */
public final class PermissionTable {

    public static final List<String> ROLES = List.of("ADMIN", "SALE", "ACCOUNTANT", "WAREHOUSE", "USER");

    public record Rule(String method, String path, Set<String> roles) {

        public boolean isPublic() {
            return roles.contains("PUBLIC");
        }

        public String api() {
            return method + " " + path;
        }
    }

    public static List<Rule> rules() {
        try {
            return new ClassPathResource("permissions.csv").getContentAsString(StandardCharsets.UTF_8).lines()
                    .filter(line -> !line.isBlank() && !line.startsWith("#"))
                    .map(line -> line.split(","))
                    .map(cells -> new Rule(cells[0], cells[1], Set.of(cells[2].trim().split(" "))))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
