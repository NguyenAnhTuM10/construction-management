package com.example.construction_management.migration;

import com.example.construction_management.support.MySqlContainerTest;
import com.example.construction_management.support.TestDatabase;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ConfigurableApplicationContext;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * AC A2, A4 và nửa đầu A5: database của bản cũ nâng cấp xong không mất dữ liệu; database hỏng thì dừng, không tự xóa gì.
 */
class LegacyDatabaseUpgradeTest extends MySqlContainerTest {

    @Autowired
    private Flyway applicationFlyway;

    @Nested
    class OldDatabaseWithData {

        private TestDatabase database;

        @BeforeEach
        void loadOldDatabaseWithUserAdditions() {
            database = TestDatabase.legacyWithData(MYSQL);
            // Thứ người dùng tự thêm
            database.execute("CREATE TABLE ghi_chu_rieng (id INT PRIMARY KEY, noi_dung VARCHAR(100))");
            database.execute("INSERT INTO ghi_chu_rieng VALUES (1, 'Nhớ gọi anh Đức')");
            database.execute("ALTER TABLE customers ADD COLUMN zalo VARCHAR(30)");
            database.execute("UPDATE customers SET zalo = '0909000111' WHERE id = 1");
            // Dữ liệu lạ
            database.execute("UPDATE customers SET debt = -1500000.50 WHERE id = 1");
            database.execute("UPDATE payments SET amount = -1 WHERE id = 1");
            database.execute("UPDATE employees SET birth_date = NULL, start_date = NULL, created_date = NULL WHERE id = 1");
        }

        @Test
        void upgradeKeepsRowCountOfEveryTable() {
            Map<String, Long> before = database.rowCounts();
            assertThat(before).containsEntry("users", 10L).containsEntry("ghi_chu_rieng", 1L);

            upgrade(database);

            // V3 thêm vai trò WAREHOUSE. 1c (AC E2, E3): bỏ inventory_audit_logs (chưa từng có dòng nào), thêm bảng tồn:
            // 20 sản phẩm, 10 dòng giữ của đơn 7, 10, 13, 14, sổ gồm 20 số đầu kỳ và 10 lần giữ, 2 bộ đếm
            before.merge("roles", 1L, Long::sum);
            assertThat(before.remove("inventory_audit_logs")).isZero();
            before.putAll(Map.of("product_stock", 20L, "stock_reservations", 10L, "stock_movements", 30L,
                    "document_counters", 2L));
            assertThat(database.rowCounts()).containsExactlyInAnyOrderEntriesOf(before);
        }

        @Test
        void upgradeKeepsMoneyStockAndSalaryTotals() {
            // 1c (AC E2): cột products.stock cũ nằm ở legacy_stock, không mất số nào
            Map<String, BigDecimal> before = totals("products.stock");
            assertThat(before.values()).allSatisfy(total -> assertThat(total).isNotZero());

            upgrade(database);

            assertThat(totals("products.legacy_stock").values())
                    .containsExactlyInAnyOrderElementsOf(before.values());
        }

        @Test
        void upgradeLeavesEveryRowUntouchedIncludingUserAdditionsAndOddData() {
            Map<String, List<Map<String, Object>>> before = allRows();

            upgrade(database);

            // 1c đổi có chủ đích: bảng trống inventory_audit_logs bị bỏ, products.stock đổi tên, orders thêm hai cột
            assertThat(before.remove("inventory_audit_logs")).isEmpty();
            before.forEach((table, rows) -> {
                List<Map<String, Object>> after = database.rows(table);
                rows.forEach(row -> {
                    Map<String, Object> expected = new LinkedHashMap<>(row);
                    if (table.equals("products")) {
                        expected.put("legacy_stock", expected.remove("stock"));
                    }
                    assertThat(after).as(table).anySatisfy(kept -> assertThat(kept).containsAllEntriesOf(expected));
                });
            });
        }

        @Test
        void upgradeKeepsVietnameseText() {
            upgrade(database);

            assertThat(database.value("SELECT name FROM employees WHERE id = 1", String.class))
                    .isEqualTo("Nguyễn Văn An");
            assertThat(database.value("SELECT name FROM categories WHERE id = 4", String.class))
                    .isEqualTo("Ống & Phụ Kiện Nước");
            assertThat(database.value("SELECT noi_dung FROM ghi_chu_rieng WHERE id = 1", String.class))
                    .isEqualTo("Nhớ gọi anh Đức");
        }

        @Test
        void upgradeSkipsV1AndRunsTheRest() {
            upgrade(database);

            assertUpgradedFromBaseline();
        }

        @Test
        void applicationStartsOnTheOldDatabaseAndUpgradesIt() {
            try (ConfigurableApplicationContext application = database.startApplication(MYSQL)) {
                assertThat(application.isRunning()).isTrue();
            }

            assertUpgradedFromBaseline();
        }

        private void assertUpgradedFromBaseline() {
            assertThat(database.history()).startsWith("1 BASELINE ok", "2 SQL ok").allMatch(run -> run.endsWith("ok"));
        }

        private Map<String, BigDecimal> totals(String productStockColumn) {
            return Stream.of("orders.total", "payments.amount", "customers.debt", productStockColumn,
                            "inventory_balances.quantity", "salaries.total_salary")
                    .collect(Collectors.toMap(Function.identity(), column -> {
                        String[] parts = column.split("\\.");
                        return database.value("SELECT SUM(" + parts[1] + ") FROM " + parts[0], BigDecimal.class);
                    }));
        }

        private Map<String, List<Map<String, Object>>> allRows() {
            return database.tables().stream().collect(Collectors.toMap(Function.identity(), database::rows));
        }
    }

    @Nested
    class BrokenOrForeignDatabase {

        @Test
        void duplicateRoleNamesStopTheUpgradeAndKeepRolesAndUsers() {
            TestDatabase database = TestDatabase.legacyWithData(MYSQL);
            database.execute("INSERT INTO roles (id, name) VALUES (9, 'SALE')");
            database.execute("UPDATE users SET role_id = 9 WHERE id = 3");
            List<Map<String, Object>> roles = database.rows("roles");
            List<Map<String, Object>> users = database.rows("users");

            assertThatThrownBy(() -> upgrade(database))
                    .isInstanceOf(FlywayException.class)
                    .hasMessageContaining("Duplicate entry 'SALE'");

            assertThat(database.rows("roles")).isEqualTo(roles);
            assertThat(database.rows("users")).isEqualTo(users);
        }

        @Test
        void unknownSchemaStopsWithoutCreatingApplicationTables() {
            TestDatabase database = TestDatabase.empty(MYSQL);
            database.execute("CREATE TABLE cua_ung_dung_khac (id INT PRIMARY KEY)");
            database.execute("INSERT INTO cua_ung_dung_khac VALUES (1)");

            assertThatThrownBy(() -> upgrade(database))
                    .isInstanceOf(FlywayException.class)
                    .hasMessageContaining("roles");

            assertThat(database.rowCounts()).containsExactly(Map.entry("cua_ung_dung_khac", 1L));
        }

        @Test
        void oldDatabaseMissingAColumnKeepsTheApplicationFromStarting() {
            TestDatabase database = TestDatabase.legacy(MYSQL);
            database.execute("ALTER TABLE orders DROP COLUMN paid_amount");

            assertThatThrownBy(() -> database.startApplication(MYSQL).close())
                    .hasStackTraceContaining("missing column [paid_amount] in table [orders]");
        }
    }

    private void upgrade(TestDatabase database) {
        database.flywayLike(applicationFlyway).migrate();
    }
}
