package com.example.construction_management.migration;

import com.example.construction_management.support.MySqlContainerTest;
import com.example.construction_management.support.TestDatabase;
import jakarta.persistence.EntityManagerFactory;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.env.PropertiesPropertySourceLoader;
import org.springframework.boot.env.PropertySourceLoader;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.FileSystemResource;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * AC A6, A7: chỉ Flyway được đổi schema. Quên viết migration, bật lại ddl-auto hay bật clean thì test hỏng.
 */
class SchemaConfigurationTest extends MySqlContainerTest {

    private static final Path MAIN_RESOURCES = Path.of("src/main/resources");

    @Autowired
    private Flyway applicationFlyway;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private DataSource applicationDataSource;

    @Test
    void noConfigurationFileLetsHibernateChangeTheSchema() throws IOException {
        // Tên đã bỏ "-", "_" và viết thường để bắt mọi cách viết Spring chấp nhận
        assertThat(configuredValues("spring.jpa.hibernate.ddlauto",
                "spring.jpa.properties.hibernate.hbm2ddl.auto",
                "spring.jpa.properties.jakarta.persistence.schemageneration.database.action"))
                .allSatisfy(setting -> assertThat(setting.value()).as(setting.toString()).isIn("validate", "none"));
    }

    @Test
    void noConfigurationFileEnablesFlywayClean() throws IOException {
        assertThat(configuredValues("spring.flyway.cleandisabled"))
                .allSatisfy(setting -> assertThat(setting.value()).as(setting.toString()).isEqualTo("true"));
    }

    @Test
    void runningApplicationOnlyValidatesTheSchema() {
        assertThat(entityManagerFactory.getProperties().get("hibernate.hbm2ddl.auto")).isEqualTo("validate");
    }

    @Test
    void runningApplicationFollowsTheFlywayContract() {
        var flyway = applicationFlyway.getConfiguration();

        assertThat(flyway.isBaselineOnMigrate()).as("baseline-on-migrate").isTrue();
        assertThat(flyway.getBaselineVersion().getVersion()).as("baseline-version").isEqualTo("1");
        assertThat(flyway.isCleanDisabled()).as("clean-disabled").isTrue();
        assertThat(flyway.isValidateOnMigrate()).as("validate-on-migrate").isTrue();
    }

    @Test
    void flywayCleanIsRefused() {
        // Chạy trên database tạm: nếu clean lỡ được bật thì không xóa database dùng chung
        TestDatabase database = TestDatabase.empty(MYSQL);
        Flyway flyway = database.flywayLike(applicationFlyway);
        flyway.migrate();

        assertThatThrownBy(flyway::clean)
                .isInstanceOf(FlywayException.class)
                .hasMessageContaining("disabled");
        assertThat(database.tables()).contains("orders", "users");
    }

    @Test
    void applicationRefusesToStartWhenAColumnAnEntityNeedsIsMissing() {
        TestDatabase database = TestDatabase.empty(MYSQL);
        database.flywayLike(applicationFlyway).migrate();
        database.execute("ALTER TABLE products DROP COLUMN unit");

        assertThatThrownBy(() -> database.startApplication(MYSQL).close())
                .hasStackTraceContaining("missing column [unit] in table [products]");
    }

    @Test
    void testsNeverUseTheDeveloperDatabase() throws SQLException {
        try (Connection connection = applicationDataSource.getConnection()) {
            assertThat(connection.getMetaData().getURL())
                    .startsWith("jdbc:mysql://" + MYSQL.getHost() + ":" + MYSQL.getMappedPort(3306) + "/")
                    .doesNotContain(":3306/");
        }
    }

    @Test
    void schemaSqlIsGone() {
        assertThat(MAIN_RESOURCES).isDirectory();
        assertThat(MAIN_RESOURCES.resolve("schema.sql")).doesNotExist();
    }

    @Test
    void sampleDataScriptRunsOnAFlywayDatabaseWithoutTouchingTheHistory() {
        TestDatabase database = TestDatabase.empty(MYSQL);
        Flyway flyway = database.flywayLike(applicationFlyway);
        flyway.migrate();
        List<String> historyBefore = database.history();

        database.runScript(new FileSystemResource("../scripts/seed_data.sql"));

        assertThat(database.rowCounts()).containsEntry("users", 10L).containsEntry("orders", 15L);
        assertThat(database.history()).isEqualTo(historyBefore);
        assertThat(flyway.migrate().migrationsExecuted).isZero();
    }

    private record Setting(String file, String name, String value) {
    }

    private static List<Setting> configuredValues(String... normalizedNames) throws IOException {
        List<Path> files;
        try (Stream<Path> paths = Files.walk(MAIN_RESOURCES)) {
            files = paths.filter(path -> path.getFileName().toString()
                    .matches("application.*\\.(yaml|yml|properties)")).toList();
        }
        assertThat(files).as("file cấu hình").isNotEmpty();

        List<Setting> settings = new ArrayList<>();
        for (Path file : files) {
            PropertySourceLoader loader = file.toString().endsWith(".properties")
                    ? new PropertiesPropertySourceLoader() : new YamlPropertySourceLoader();
            for (PropertySource<?> source : loader.load(file.toString(), new FileSystemResource(file))) {
                for (String name : ((EnumerablePropertySource<?>) source).getPropertyNames()) {
                    String normalized = name.toLowerCase(Locale.ROOT).replace("-", "").replace("_", "");
                    if (List.of(normalizedNames).contains(normalized)) {
                        settings.add(new Setting(file.toString(), name, String.valueOf(source.getProperty(name))));
                    }
                }
            }
        }
        return settings;
    }
}
