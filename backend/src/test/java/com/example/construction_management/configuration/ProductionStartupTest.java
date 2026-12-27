package com.example.construction_management.configuration;

import com.example.construction_management.support.MySqlContainerTest;
import com.example.construction_management.support.RunningApplication;
import com.example.construction_management.support.TestDatabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** AC C1, C3, C4, C5, C6, C7: môi trường không đặt profile. */
@ExtendWith(OutputCaptureExtension.class)
class ProductionStartupTest extends MySqlContainerTest {

    @Test
    void anEmptyDatabaseGetsFiveRolesNoAccountAndEverythingOptionalClosed(CapturedOutput output) {
        TestDatabase database = TestDatabase.empty(MYSQL);

        try (RunningApplication application = start(database, Startup.SECRET)) {
            assertThat(application.context().getEnvironment().getActiveProfiles()).isEmpty();
            assertThat(database.value("SELECT COUNT(*) FROM users", Long.class)).isZero();
            assertThat(database.value("SELECT GROUP_CONCAT(name ORDER BY name) FROM roles", String.class))
                    .isEqualTo("ACCOUNTANT,ADMIN,SALE,USER,WAREHOUSE");
            assertThat(Startup.warnings(output.getAll()))
                    .contains("BOOTSTRAP_ADMIN_USERNAME", "BOOTSTRAP_ADMIN_PASSWORD");
            assertThat(application.api().get("/v3/api-docs", null).status()).isIn(401, 403, 404);
            assertThat(application.api().get("/swagger-ui/index.html", null).status()).isIn(401, 403, 404);
            assertThat(Startup.allowedOrigin(application, "http://localhost:5173")).isNull();
            assertThat(Startup.allowedOrigin(application, "http://localhost:3000")).isNull();
        }
    }

    @Test
    void theFirstAdminComesFromTheVariablesOnceAndIsNeverReset() {
        TestDatabase database = TestDatabase.empty(MYSQL);
        String[] first = {Startup.SECRET, "BOOTSTRAP_ADMIN_USERNAME=quantri", "BOOTSTRAP_ADMIN_PASSWORD=Dung-8kt"};

        try (RunningApplication application = start(database, first)) {
            String token = application.api().login("quantri", "Dung-8kt").access();
            assertThat(application.api().get("/auth/me", token).data().path("role").asString()).isEqualTo("ADMIN");
        }
        assertThat(database.value("SELECT email FROM users WHERE username = 'quantri'", String.class))
                .isEqualTo("quantri@localhost");

        try (RunningApplication application = start(database, Startup.SECRET,
                "BOOTSTRAP_ADMIN_USERNAME=quantri", "BOOTSTRAP_ADMIN_PASSWORD=Mat-khau-khac-1")) {
            application.api().login("quantri", "Dung-8kt");
        }
        try (RunningApplication application = start(database, Startup.SECRET,
                "BOOTSTRAP_ADMIN_USERNAME=quantri2", "BOOTSTRAP_ADMIN_PASSWORD=Mat-khau-khac-2")) {
            assertThat(application.api().loginReply("quantri2", "Mat-khau-khac-2").status()).isEqualTo(401);
        }
        assertThat(database.value("SELECT COUNT(*) FROM users", Long.class)).isEqualTo(1);
    }

    @Test
    void theConfiguredOriginsAndSwaggerAreOpenedExactly() {
        TestDatabase database = TestDatabase.empty(MYSQL);

        try (RunningApplication application = start(database, "JWT_SECRET=dung-32-byte-0123456789-abcdefgh",
                "CORS_ALLOWED_ORIGINS= https://a.example , ,https://b.example:8443,", "SWAGGER_ENABLED=true",
                "BOOTSTRAP_ADMIN_USERNAME=sep", "BOOTSTRAP_ADMIN_PASSWORD=Mat-khau-sep-1",
                "BOOTSTRAP_ADMIN_EMAIL=sep@cong-ty.vn")) {
            assertThat(List.of("https://a.example", "https://b.example:8443")).allSatisfy(origin ->
                    assertThat(Startup.allowedOrigin(application, origin)).isEqualTo(origin));
            assertThat(List.of("https://b.example", "http://a.example", "https://a.example.evil.example",
                    "http://localhost:5173")).allSatisfy(origin ->
                    assertThat(Startup.allowedOrigin(application, origin)).as(origin).isNull());
            assertThat(application.api().get("/v3/api-docs", null).status()).isEqualTo(200);
        }
        assertThat(database.value("SELECT email FROM users WHERE username = 'sep'", String.class))
                .isEqualTo("sep@cong-ty.vn");
    }

    @Test
    void anOldAccountStillOnItsDefaultPasswordIsNamedInAWarning(CapturedOutput output) {
        TestDatabase database = TestDatabase.legacyWithData(MYSQL);
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        insertUser(database, "admin1", encoder.encode("admin123"), 1);
        insertUser(database, "sale1", encoder.encode("Da-doi-mat-khau-1"), 2);
        long users = database.value("SELECT COUNT(*) FROM users", Long.class);

        try (RunningApplication ignored = start(database, Startup.SECRET)) {
            assertThat(Startup.warnings(output.getAll())).contains("admin1").doesNotContain("sale1");
            assertThat(output.getAll()).doesNotContain("admin123");
            assertThat(database.value("SELECT COUNT(*) FROM users", Long.class)).isEqualTo(users);
        }
    }

    private static void insertUser(TestDatabase database, String username, String hash, long roleId) {
        database.execute("INSERT INTO users (username, email, password, role_id) VALUES ('%s', '%s@old.local', '%s', %d)"
                .formatted(username, username, hash, roleId));
    }

    private static RunningApplication start(TestDatabase database, String... variables) {
        return RunningApplication.start(database, MYSQL, Startup.arguments(variables));
    }
}
