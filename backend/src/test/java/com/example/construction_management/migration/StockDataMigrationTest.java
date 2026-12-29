package com.example.construction_management.migration;

import com.example.construction_management.support.MySqlContainerTest;
import com.example.construction_management.support.Reply;
import com.example.construction_management.support.RunningApplication;
import com.example.construction_management.support.StockInvariants;
import com.example.construction_management.support.TestDatabase;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** AC E1–E5, E7: chuyển dữ liệu cũ. Dữ liệu được chèn bằng cột cũ {@code products.stock} rồi mới nâng cấp. */
class StockDataMigrationTest extends MySqlContainerTest {

    @Autowired
    private Flyway applicationFlyway;

    @Nested
    class OldSampleData {

        /** Số mong đợi tính tay từ seed-1fc6222.sql; cách tính ghi ở từng phương thức. */
        @Test
        void openOrdersAreReservedOldestFirstAndDeliveredOnesFollowTheirSlips() {
            TestDatabase database = upgraded(TestDatabase.legacyWithData(MYSQL));

            // Đơn mở theo ngày: 7, 10, 11, 13, 14. Xi măng có 380, đơn 10 giữ 200, đơn 11 cần thêm 200 nên bị từ chối.
            // Đơn 1, 3, 4, 8 đủ phiếu; đơn 2 thiếu thép trong phiếu; 5, 6, 9, 12 không có phiếu; 15 đã hủy.
            assertThat(strings(database, "SELECT CONCAT(id, ' ', IFNULL(stock_status, '-')) FROM orders ORDER BY id"))
                    .containsExactly("1 ISSUED", "2 -", "3 ISSUED", "4 ISSUED", "5 -", "6 -", "7 RESERVED",
                            "8 ISSUED", "9 -", "10 RESERVED", "11 REJECTED", "12 -", "13 RESERVED", "14 RESERVED",
                            "15 RELEASED");
            assertThat(strings(database, "SELECT CONCAT(order_id, ' ', product_id, ' ', quantity)"
                    + " FROM stock_reservations WHERE quantity > 0 ORDER BY order_id, product_id"))
                    .containsExactly("7 8 10", "7 9 10", "7 10 16", "10 1 200", "10 4 5000", "13 8 5", "13 9 7",
                            "14 1 55", "14 5 600", "14 6 400");
        }

        @Test
        void onHandIsTheSumOfTheWarehouseRowsWhichStayUntouched() {
            TestDatabase database = TestDatabase.legacyWithData(MYSQL);
            List<String> balances = strings(database, BALANCES);
            List<String> oldStock = strings(database,
                    "SELECT CONCAT(id, ' ', stock) FROM products ORDER BY id");

            upgraded(database);

            assertThat(strings(database, BALANCES)).isEqualTo(balances);
            assertThat(strings(database, "SELECT CONCAT(id, ' ', legacy_stock) FROM products ORDER BY id"))
                    .isEqualTo(oldStock);
            assertThat(strings(database, "SELECT column_name FROM information_schema.columns"
                    + " WHERE table_schema = DATABASE() AND table_name = 'products' AND column_name = 'stock'"))
                    .isEmpty();
            assertThat(strings(database, "SELECT CONCAT(product_id, ' ', on_hand, ' ', reserved)"
                    + " FROM product_stock WHERE product_id IN (1, 4, 5, 8, 19) ORDER BY product_id"))
                    .containsExactly("1 380 255", "4 7000 5000", "5 2300 600", "8 55 15", "19 350 0");
            assertThat(database.value("SELECT SUM(on_hand) FROM product_stock", Long.class)).isEqualTo(18130);
            assertThat(database.value("SELECT SUM(reserved) FROM product_stock", Long.class)).isEqualTo(6303);
        }

        @Test
        void countersStartAfterTheHighestOldCodeAndASecondRunReservesNothingAgain() {
            TestDatabase database = upgraded(TestDatabase.legacyWithData(MYSQL));
            assertThat(strings(database, "SELECT CONCAT(prefix, ' ', last_number) FROM document_counters"
                    + " ORDER BY prefix")).containsExactly("PN 6", "PX 5");
            List<String> movements = strings(database, "SELECT source_key FROM stock_movements ORDER BY id");

            assertThat(database.flywayLike(applicationFlyway).migrate().migrationsExecuted).isZero();

            assertThat(strings(database, "SELECT source_key FROM stock_movements ORDER BY id")).isEqualTo(movements);
        }
    }

    @Nested
    class CraftedOldData {

        @Test
        void theOlderOrderWinsEvenWhenItWasInsertedLater() {
            TestDatabase database = oldDatabaseWith(10);
            order(database, 1, "PENDING", "2025-02-01", 8);
            order(database, 2, "PENDING", "2025-01-01", 8);

            upgraded(database);

            assertThat(statusOf(database, 1)).isEqualTo("REJECTED");
            assertThat(statusOf(database, 2)).isEqualTo("RESERVED");
        }

        @Test
        void partlyAndFullyIssuedOpenOrdersHoldOnlyTheRest() {
            TestDatabase database = oldDatabaseWith(100);
            order(database, 1, "PROCESSING", "2025-01-01", 10);
            slip(database, 1, 1, "COMPLETED", 4);
            order(database, 2, "PROCESSING", "2025-01-02", 10);
            slip(database, 2, 2, "COMPLETED", 6);
            slip(database, 3, 2, "COMPLETED", 4);
            order(database, 3, "CONFIRMED", "2025-01-03", 10);
            slip(database, 4, 3, "PENDING", 10);
            slip(database, 5, 3, "CANCELLED", 10);

            upgraded(database);

            assertThat(statusOf(database, 1)).isEqualTo("RESERVED");
            assertThat(statusOf(database, 2)).isEqualTo("ISSUED");
            assertThat(statusOf(database, 3)).isEqualTo("RESERVED");
            assertThat(strings(database, "SELECT CONCAT(order_id, ' ', quantity) FROM stock_reservations"
                    + " WHERE quantity > 0 ORDER BY order_id")).containsExactly("1 6", "3 10");
        }

        @Test
        void anOrderShortOfOneProductHoldsNoneOfThemAndDuplicateLinesAreAddedUp() {
            TestDatabase database = oldDatabaseWith(100);
            database.execute("INSERT INTO products (id, code, name, stock) VALUES (2, 'SP2', 'Không có dòng tồn', 9)");
            order(database, 1, "PENDING", "2025-01-01", 5);
            item(database, 1, 2, 1);
            order(database, 2, "PENDING", "2025-01-02", 60);
            item(database, 2, 1, 60);
            order(database, 3, "PENDING", "2025-01-03", 30);
            item(database, 3, 1, 30);
            order(database, 4, "CANCELLED", "2025-01-04", 30);

            upgraded(database);

            assertThat(statusOf(database, 1)).isEqualTo("REJECTED");
            assertThat(statusOf(database, 2)).isEqualTo("REJECTED");
            assertThat(statusOf(database, 3)).isEqualTo("RESERVED");
            assertThat(statusOf(database, 4)).isEqualTo("RELEASED");
            assertThat(strings(database, "SELECT CONCAT(order_id, ' ', product_id, ' ', quantity)"
                    + " FROM stock_reservations WHERE quantity > 0")).containsExactly("3 1 60");
            assertThat(strings(database, "SELECT CONCAT(product_id, ' ', on_hand, ' ', reserved)"
                    + " FROM product_stock ORDER BY product_id")).containsExactly("1 100 60", "2 0 0");
        }

        @Test
        void deliveredOrdersAreIssuedOnlyWhenTheirSlipsCoverEverything() {
            TestDatabase database = oldDatabaseWith(100);
            order(database, 1, "SHIPPING", "2025-01-01", 10);
            slip(database, 1, 1, "COMPLETED", 10);
            order(database, 2, "COMPLETED", "2025-01-02", 10);
            slip(database, 2, 2, "COMPLETED", 9);
            order(database, 3, "COMPLETED", "2025-01-03", 10);
            slip(database, 3, 3, "PENDING", 10);

            upgraded(database);

            assertThat(statusOf(database, 1)).isEqualTo("ISSUED");
            assertThat(statusOf(database, 2)).isNull();
            assertThat(statusOf(database, 3)).isNull();
            assertThat(database.value("SELECT on_hand FROM product_stock WHERE product_id = 1", Integer.class))
                    .isEqualTo(100);
        }

        @Test
        void countersIgnoreForeignCodesAndKeepGoingPastThreeDigits() {
            TestDatabase database = oldDatabaseWith(100);
            int id = 0;
            for (String code : List.of("PN999", "PN1000", "DC001", "PX-SEED-20250101-1", "PX007", "PNX5")) {
                slip(database, ++id, null, "COMPLETED", 1);
                database.execute("UPDATE inventory_transactions SET transaction_code = '" + code + "' WHERE id = " + id);
            }

            upgraded(database);

            assertThat(strings(database, "SELECT CONCAT(prefix, ' ', last_number) FROM document_counters"
                    + " ORDER BY prefix")).containsExactly("PN 1000", "PX 7");
        }

        /**
         * MySQL không hoàn tác DDL nên Flyway ghi lại lần chạy hỏng; sau khi sửa số phải {@code repair} rồi chạy lại.
         */
        @Test
        void negativeStockStopsTheUpgradeBeforeAnyChangeAndCanBeRetriedAfterTheFix() {
            TestDatabase database = oldDatabaseWith(100);
            database.execute("UPDATE inventory_balances SET quantity = -3");
            Flyway flyway = database.flywayLike(applicationFlyway);

            assertThatThrownBy(flyway::migrate)
                    .isInstanceOf(FlywayException.class)
                    .hasStackTraceContaining("KHO-CU")
                    .hasStackTraceContaining("SP-CU");

            assertThat(database.tables()).doesNotContain("product_stock", "stock_movements");
            assertThat(database.value("SELECT stock FROM products WHERE id = 1", Integer.class)).isEqualTo(100);
            assertThat(database.value("SELECT quantity FROM inventory_balances", Integer.class)).isEqualTo(-3);

            database.execute("UPDATE inventory_balances SET quantity = 3");
            flyway.repair();
            upgraded(database);

            assertThat(database.value("SELECT on_hand FROM product_stock WHERE product_id = 1", Integer.class))
                    .isEqualTo(3);
        }
    }

    /** Form phiếu của bản cũ không gửi orderId: hàng đã trừ kho nhưng không biết của đơn nào. */
    @Test
    void anOldSaleSlipWithoutAnOrderLeavesOrdersToTheUsualRulesAndIsListed() {
        TestDatabase database = TestDatabase.legacyWithData(MYSQL);
        // Đúng các món của đơn 5, đơn đã giao không có phiếu
        database.execute("INSERT INTO inventory_transactions (id, transaction_code, warehouse_id, type, reason,"
                + " status, transaction_date, created_date) VALUES (100, 'PX100', 1, 'OUT', 'SALE', 'COMPLETED',"
                + " '2025-02-16 08:00:00', '2025-02-16 08:00:00')");
        database.execute("INSERT INTO inventory_transaction_items (transaction_id, product_id, quantity, unit_price)"
                + " VALUES (100, 20, 20, 68000), (100, 12, 200, 14500), (100, 11, 10, 68000)");
        upgraded(database);

        assertThat(statusOf(database, 5)).isNull();
        assertThat(statusOf(database, 7)).isEqualTo("RESERVED");
        assertThat(database.value("SELECT SUM(reserved) FROM product_stock", Long.class)).isEqualTo(6303);

        try (RunningApplication application = RunningApplication.start(database, MYSQL,
                "--JWT_SECRET=khoa-cho-test-cau-hinh-dai-hon-32-byte-0123456789")) {
            String admin = application.api().login("admin", "123456").access();
            JsonNode listed = application.api().get("/inventory/reconciliation", admin).data()
                    .path("unlinkedSaleSlips");
            assertThat(listed).hasSize(1);
            assertThat(listed.get(0).path("transactionCode").asString()).isEqualTo("PX100");

            Reply linked = application.api().post("/inventory/transactions/100/link-order", admin,
                    Map.of("orderId", 5));

            assertThat(linked.status()).as("%s", linked).isEqualTo(200);
            assertThat(statusOf(database, 5)).isEqualTo("ISSUED");
            StockInvariants.assertHolds(new JdbcTemplate(database.dataSource()));
        }
    }

    @Test
    void theSeedScriptFillsAnUpgradedDatabaseConsistently() {
        TestDatabase database = upgraded(TestDatabase.empty(MYSQL));

        database.runScript(new FileSystemResource("../scripts/seed_data.sql"));

        StockInvariants.assertHolds(new JdbcTemplate(database.dataSource()));
        assertThat(database.value("SELECT COUNT(*) FROM product_stock", Long.class))
                .isEqualTo(database.value("SELECT COUNT(*) FROM products", Long.class));
        assertThat(strings(database, """
                SELECT c.prefix FROM document_counters c
                WHERE c.last_number < (SELECT COALESCE(MAX(CAST(SUBSTRING(t.transaction_code, 3) AS UNSIGNED)), 0)
                    FROM inventory_transactions t WHERE t.transaction_code REGEXP CONCAT('^', c.prefix, '[0-9]+$'))"""))
                .as("bộ đếm đứng sau mã lớn nhất đã có").isEmpty();
    }

    private static final String BALANCES = "SELECT CONCAT_WS(' ', id, warehouse_id, product_id, quantity,"
            + " average_cost, last_updated) FROM inventory_balances ORDER BY id";

    /** Nâng cấp rồi kiểm luôn bất biến. */
    private TestDatabase upgraded(TestDatabase database) {
        database.flywayLike(applicationFlyway).migrate();
        StockInvariants.assertHolds(new JdbcTemplate(database.dataSource()));
        return database;
    }

    /** Database bản cũ có một kho, một sản phẩm (id 1) và một khách. */
    private static TestDatabase oldDatabaseWith(int quantity) {
        TestDatabase database = TestDatabase.legacy(MYSQL);
        database.execute("INSERT INTO warehouses (id, code, name) VALUES (1, 'KHO-CU', 'Kho cũ')");
        database.execute("INSERT INTO products (id, code, name, stock) VALUES (1, 'SP-CU', 'Hàng cũ', " + quantity + ")");
        database.execute("INSERT INTO inventory_balances (warehouse_id, product_id, quantity, average_cost)"
                + " VALUES (1, 1, " + quantity + ", 1000)");
        database.execute("INSERT INTO customers (id, name, debt) VALUES (1, 'Khách cũ', 0)");
        return database;
    }

    /** Đơn một dòng sản phẩm 1. */
    private static void order(TestDatabase database, int id, String status, String date, int quantity) {
        database.execute("INSERT INTO orders (id, customer_id, status, created_date, total) VALUES (" + id + ", 1, '"
                + status + "', '" + date + " 08:00:00', 1000)");
        item(database, id, 1, quantity);
    }

    private static void item(TestDatabase database, int order, int product, int quantity) {
        database.execute("INSERT INTO order_items (order_id, product_id, quantity, price, subtotal) VALUES ("
                + order + ", " + product + ", " + quantity + ", 1000, 1000)");
    }

    /** Phiếu xuất bán của bản cũ cho sản phẩm 1. */
    private static void slip(TestDatabase database, int id, Integer order, String status, int quantity) {
        database.execute("INSERT INTO inventory_transactions (id, transaction_code, warehouse_id, type, reason,"
                + " order_id, status, transaction_date, created_date) VALUES (" + id + ", 'PX" + (100 + id)
                + "', 1, 'OUT', 'SALE', " + order + ", '" + status + "', NOW(), NOW())");
        database.execute("INSERT INTO inventory_transaction_items (transaction_id, product_id, quantity, unit_price)"
                + " VALUES (" + id + ", 1, " + quantity + ", 1000)");
    }

    private static String statusOf(TestDatabase database, int order) {
        return database.value("SELECT stock_status FROM orders WHERE id = " + order, String.class);
    }

    private static List<String> strings(TestDatabase database, String sql) {
        return new JdbcTemplate(database.dataSource()).queryForList(sql, String.class);
    }
}
