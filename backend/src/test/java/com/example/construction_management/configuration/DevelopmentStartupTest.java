package com.example.construction_management.configuration;

import com.example.construction_management.support.MySqlContainerTest;
import com.example.construction_management.support.RunningApplication;
import com.example.construction_management.support.TestDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.FileSystemResource;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC C2, C7: profile dev. */
class DevelopmentStartupTest extends MySqlContainerTest {

    @Test
    void devNeedsNoSecretOpensSwaggerAndNeverResetsAChangedPassword() {
        TestDatabase database = TestDatabase.empty(MYSQL);
        String changed = "$2a$10$abcdefghijklmnopqrstuuKQ1m0Zf0c7Qm5m5m5m5m5m5m5m5m5m";

        try (RunningApplication application = start(database)) {
            assertThat(application.api().get("/v3/api-docs", null).status()).isEqualTo(200);
        }
        database.execute("UPDATE users SET password = '" + changed + "' WHERE username = 'sale1'");
        try (RunningApplication ignored = start(database)) {
            assertThat(database.value("SELECT password FROM users WHERE username = 'sale1'", String.class))
                    .isEqualTo(changed);
            assertThat(database.value("SELECT COUNT(*) FROM users", Long.class)).isEqualTo(4);
        }
    }

    /** AC G7, phần Dev: tài khoản tạo từ trước mà chưa gắn thì được gắn; không đụng mật khẩu và liên kết đã có. */
    @Test
    void devLinksOldStaffAccountsWithoutTouchingPasswordsOrExistingLinks() {
        TestDatabase database = TestDatabase.empty(MYSQL);
        String changed = "$2a$10$abcdefghijklmnopqrstuuKQ1m0Zf0c7Qm5m5m5m5m5m5m5m5m5m";
        try (RunningApplication ignored = start(database)) {
            assertThat(unlinkedStaff(database)).isZero();
        }
        Long freed = employeeOf(database, "warehouse1");
        // warehouse1 nhường nhân viên cho accountant1: accountant1 đang gắn một nhân viên khác mẫu của nó
        database.execute("UPDATE users SET employee_id = NULL WHERE username IN ('sale1','accountant1','warehouse1')");
        database.execute("UPDATE users SET employee_id = " + freed + " WHERE username = 'accountant1'");
        database.execute("UPDATE users SET password = '" + changed + "' WHERE username = 'sale1'");

        try (RunningApplication ignored = start(database)) {
            assertThat(unlinkedStaff(database)).isZero();
            assertThat(employeeOf(database, "accountant1")).isEqualTo(freed);
            assertThat(database.value("SELECT password FROM users WHERE username = 'sale1'", String.class))
                    .isEqualTo(changed);
        }
    }

    @Test
    void dockerComposeSaysItRunsTheDevProfile() throws IOException {
        try (InputStream file = new FileSystemResource("../docker-compose.yaml").getInputStream()) {
            Map<String, Map<String, Map<String, Object>>> compose = new Yaml().load(file);
            Object environment = compose.get("services").get("backend").get("environment");
            List<String> variables = environment instanceof Map<?, ?> map
                    ? map.entrySet().stream().map(entry -> entry.getKey() + "=" + entry.getValue()).toList()
                    : ((List<?>) environment).stream().map(String::valueOf).toList();

            assertThat(variables).contains("SPRING_PROFILES_ACTIVE=dev");
        }
    }

    private static long unlinkedStaff(TestDatabase database) {
        return database.value("SELECT COUNT(*) FROM users WHERE username IN ('sale1','accountant1','warehouse1')"
                + " AND employee_id IS NULL", Long.class);
    }

    private static Long employeeOf(TestDatabase database, String username) {
        return database.value("SELECT employee_id FROM users WHERE username = '" + username + "'", Long.class);
    }

    private static RunningApplication start(TestDatabase database) {
        return RunningApplication.start(database, MYSQL, Startup.arguments("spring.profiles.active=dev"));
    }
}
