package com.example.construction_management.configuration;

import com.example.construction_management.support.MySqlContainerTest;
import com.example.construction_management.support.TestDatabase;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySourcesPropertyResolver;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** AC C1, C4, C6, AC-1.4: cấu hình sai thì ứng dụng không khởi động và nói rõ biến nào. */
@ExtendWith(OutputCaptureExtension.class)
class RefusedStartupTest extends MySqlContainerTest {

    private static final String OLD_KEY = "mySecretKeyForJWTTokenGenerationAndValidation12345678901234567890";

    @Autowired
    private Flyway applicationFlyway;

    /** Các lần khởi động bị từ chối không ghi gì, nên dùng chung một database đã migrate cho nhanh. */
    private static TestDatabase database;

    @BeforeEach
    void emptyMigratedDatabase() {
        if (database == null) {
            database = TestDatabase.empty(MYSQL);
            database.flywayLike(applicationFlyway).migrate();
        }
    }

    static Stream<Arguments> unusableSecrets() throws IOException {
        return Stream.of(
                Arguments.of("thiếu", null),
                Arguments.of("rỗng", ""),
                Arguments.of("toàn khoảng trắng", " ".repeat(40)),
                Arguments.of("31 byte", "Kh0a-ngan-31-byte-abcdefghijklm"),
                Arguments.of("khóa cũ trong repo", OLD_KEY));
    }

    @ParameterizedTest(name = "JWT_SECRET {0}")
    @MethodSource("unusableSecrets")
    void outsideDevAnUnusableJwtSecretStopsTheApplication(String name, String secret, CapturedOutput output) {
        assertRefused(secret, output);
    }

    @ParameterizedTest(name = "khóa dev trong application-dev.yaml")
    @ValueSource(strings = "application-dev.yaml")
    void outsideDevTheDevelopmentSecretStopsTheApplication(String file, CapturedOutput output) throws IOException {
        String secret = developmentSecret(file);
        assertThat(secret).as("app.jwt.secret trong " + file).isNotBlank();

        assertRefused(secret, output);
    }

    @ParameterizedTest
    @ValueSource(strings = {"*", "https://cua-hang.example,*", "https://*.example"})
    void aWildcardOriginStopsTheApplication(String origins) {
        assertThatThrownBy(() -> database.run(MYSQL,
                Startup.arguments(Startup.SECRET, "CORS_ALLOWED_ORIGINS=" + origins)).close())
                .hasStackTraceContaining("CORS_ALLOWED_ORIGINS");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Ngan-77"})
    void aBootstrapAdminWithAnUnusablePasswordStopsTheApplication(String password) {
        assertThatThrownBy(() -> database.run(MYSQL, Startup.arguments(Startup.SECRET,
                "BOOTSTRAP_ADMIN_USERNAME=quantri", "BOOTSTRAP_ADMIN_PASSWORD=" + password)).close())
                .hasStackTraceContaining("BOOTSTRAP_ADMIN_PASSWORD");
        assertThat(database.value("SELECT COUNT(*) FROM users", Long.class)).isZero();
    }

    private void assertRefused(String secret, CapturedOutput output) {
        String[] arguments = secret == null
                ? Startup.arguments() : Startup.arguments("JWT_SECRET=" + secret);

        assertThatThrownBy(() -> database.run(MYSQL, arguments).close())
                .hasStackTraceContaining("JWT_SECRET")
                .satisfies(error -> {
                    if (secret != null && !secret.isBlank()) {
                        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
                            assertThat(String.valueOf(cause.getMessage())).doesNotContain(secret);
                        }
                        assertThat(output.getAll()).doesNotContain(secret);
                    }
                });
    }

    private static String developmentSecret(String file) throws IOException {
        ClassPathResource resource = new ClassPathResource(file);
        assertThat(resource.exists()).as(file).isTrue();
        MutablePropertySources sources = new MutablePropertySources();
        new YamlPropertySourceLoader().load(file, resource).forEach(sources::addLast);
        return new PropertySourcesPropertyResolver(sources).getProperty("app.jwt.secret");
    }
}
