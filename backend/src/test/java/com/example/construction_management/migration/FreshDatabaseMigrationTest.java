package com.example.construction_management.migration;

import com.example.construction_management.support.MySqlContainerTest;
import com.example.construction_management.support.TestDatabase;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * AC A1 và nửa sau A5: database trống thì Flyway chạy từ V1 và dựng đủ bảng; chạy lại thì không có migration nào.
 */
class FreshDatabaseMigrationTest extends MySqlContainerTest {

    @Autowired
    private Flyway applicationFlyway;

    private TestDatabase database;
    private Flyway flyway;

    @BeforeEach
    void migrateEmptyDatabase() {
        database = TestDatabase.empty(MYSQL);
        flyway = database.flywayLike(applicationFlyway);
        flyway.migrate();
    }

    @Test
    void emptyDatabaseGetsEveryTableOfTheOldApplication() {
        assertThat(database.tables()).containsExactlyInAnyOrder(
                "categories", "customers", "departments", "employees", "forecast_predictions",
                "inventory_audit_logs", "inventory_balances", "inventory_transaction_items",
                "inventory_transactions", "order_items", "orders", "payments", "products", "refresh_tokens",
                "roles", "salaries", "salary_configs", "suppliers", "tasks", "users", "warehouses");
    }

    @Test
    void emptyDatabaseRunsEveryMigrationFromV1WithoutBaseline() {
        assertThat(database.history()).startsWith("1 SQL ok", "2 SQL ok").allMatch(run -> run.endsWith("SQL ok"));
    }

    @Test
    void secondMigrateRunsNothing() {
        List<String> firstRun = database.history();

        assertThat(flyway.migrate().migrationsExecuted).isZero();
        assertThat(database.history()).isEqualTo(firstRun);
    }

    @Test
    void roleNamesAreUnique() {
        database.execute("INSERT INTO roles (name) VALUES ('SALE')");

        assertThatThrownBy(() -> database.execute("INSERT INTO roles (name) VALUES ('SALE')"))
                .isInstanceOf(DuplicateKeyException.class);
    }
}
