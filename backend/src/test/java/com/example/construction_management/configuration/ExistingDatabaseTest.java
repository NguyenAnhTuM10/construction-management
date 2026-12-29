package com.example.construction_management.configuration;

import com.example.construction_management.support.MySqlContainerTest;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.RunningApplication;
import com.example.construction_management.support.TestDatabase;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** AC C8, D10: database của bản cũ. Mọi tài khoản trong seed cũ có mật khẩu 123456. */
class ExistingDatabaseTest extends MySqlContainerTest {

    private static final String PASSWORD = "123456";

    @Autowired
    private Flyway applicationFlyway;

    @Test
    void anExistingWarehouseRoleIsNotDuplicated() {
        TestDatabase database = TestDatabase.legacyWithData(MYSQL);
        database.execute("INSERT INTO roles (name) VALUES ('WAREHOUSE')");

        database.flywayLike(applicationFlyway).migrate();

        assertThat(database.value("SELECT COUNT(*) FROM roles WHERE name = 'WAREHOUSE'", Long.class)).isEqualTo(1);
    }

    @Test
    void roleNamesInAnotherLetterCaseAreNormalizedInPlace() {
        TestDatabase database = TestDatabase.legacyWithData(MYSQL);
        database.execute("UPDATE roles SET name = 'Sale' WHERE name = 'SALE'");
        long id = database.value("SELECT id FROM roles WHERE name = 'SALE'", Long.class);

        database.flywayLike(applicationFlyway).migrate();

        assertThat(database.value("SELECT name FROM roles WHERE id = " + id, String.class)).isEqualTo("SALE");
        assertThat(database.value("SELECT COUNT(*) FROM roles", Long.class)).isEqualTo(5);
    }

    @Test
    void oldAndUnknownRolesAreHandledWithoutServerErrors() {
        TestDatabase database = TestDatabase.legacyWithData(MYSQL);
        database.execute("INSERT INTO roles (id, name) VALUES (20, 'WAREHOUSE_MANAGER'), (21, 'THUC_TAP')");
        database.execute("UPDATE users SET role_id = 20 WHERE username = 'phuong.nguyen'");
        database.execute("UPDATE users SET role_id = 21 WHERE username = 'giang.tran'");
        database.execute("UPDATE users SET role_id = NULL WHERE username = 'khai.phan'");

        try (RunningApplication application = start(database)) {
            assertThat(database.value("SELECT COUNT(*) FROM roles WHERE name = 'WAREHOUSE'", Long.class)).isEqualTo(1);
            assertThat(database.value("SELECT COUNT(*) FROM roles WHERE name = 'WAREHOUSE_MANAGER'", Long.class))
                    .isZero();
            String keeper = application.api().login("phuong.nguyen", PASSWORD).access();
            assertThat(application.api().get("/auth/me", keeper).data().path("role").asString()).isEqualTo("WAREHOUSE");
            assertThat(application.api().get("/suppliers", keeper).status()).isEqualTo(200);

            for (String username : List.of("giang.tran", "khai.phan")) {
                Reply login = application.api().loginReply(username, PASSWORD);
                assertThat(login.status()).as("%s: %s", username, login).isIn(200, 401, 403);
                if (login.status() == 200) {
                    String token = login.data().path("accessToken").asString();
                    for (String path : List.of("/orders", "/products", "/customers", "/inventory/balances")) {
                        assertThat(application.api().get(path, token).status()).as("%s %s", username, path)
                                .isIn(401, 403);
                    }
                }
            }
        }
    }

    /**
     * Mẫu đã đổi có chủ đích ở 1c (AC D3, E2–E4, G2): {@code stock} là số bán được, sản phẩm thêm {@code onHand},
     * {@code reserved}, đơn thêm {@code stockStatus}. Số trong mẫu tính tay từ seed cũ.
     */
    @Test
    void adminGetsTheSameJsonAsBeforeCharacterForCharacter() throws IOException {
        TestDatabase database = TestDatabase.legacyWithData(MYSQL);
        Map<?, ?> samples = new JsonMapper()
                .readValue(new ClassPathResource("api-1fc6222/index.json").getInputStream(), Map.class);
        assertThat(samples).isNotEmpty();

        try (RunningApplication application = start(database)) {
            String token = application.api().login("admin", PASSWORD).access();
            List<String> differences = new ArrayList<>();
            for (Map.Entry<?, ?> sample : samples.entrySet()) {
                String expected = new ClassPathResource("api-1fc6222/" + sample.getValue())
                        .getContentAsString(StandardCharsets.UTF_8).strip();
                String actual = withoutTimestamp(application.api().get((String) sample.getKey(), token).body());
                if (!actual.equals(withoutTimestamp(expected))) {
                    differences.add(sample.getKey() + "\n  cũ:  " + expected + "\n  mới: " + actual);
                }
            }

            assertThat(differences).isEmpty();
        }
    }

    private static String withoutTimestamp(String body) {
        return body.replaceAll(",\"timestamp\":\"[^\"]*\"", "");
    }

    private static RunningApplication start(TestDatabase database) {
        return RunningApplication.start(database, MYSQL, Startup.arguments(Startup.SECRET));
    }
}
