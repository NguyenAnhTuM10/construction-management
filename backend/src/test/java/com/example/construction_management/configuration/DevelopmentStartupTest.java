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

    private static RunningApplication start(TestDatabase database) {
        return RunningApplication.start(database, MYSQL, Startup.arguments("spring.profiles.active=dev"));
    }
}
