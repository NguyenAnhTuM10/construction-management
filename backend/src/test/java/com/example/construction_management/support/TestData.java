package com.example.construction_management.support;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Tạo dữ liệu thẳng vào database, không đi qua service đang được kiểm. */
public final class TestData {

    public static final String PASSWORD = "Mat-khau-test-9182";

    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;

    public TestData(JdbcTemplate jdbc, PasswordEncoder encoder) {
        this.jdbc = jdbc;
        this.encoder = encoder;
    }

    public static String unique(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    public long roleId(String name) {
        return jdbc.queryForObject("SELECT id FROM roles WHERE name = ?", Long.class, name);
    }

    public long department() {
        return insert("departments", "name", unique("PB "));
    }

    public long employee() {
        return employee(unique("NV "), new BigDecimal("9000000"),
                String.valueOf(ThreadLocalRandom.current().nextLong(100_000_000_000L, 999_999_999_999L)),
                "1 Đường Thử");
    }

    public long employee(String name, BigDecimal salary, String idCard, String address) {
        return insert("employees", "name", name, "base_salary", salary, "id_card", idCard, "address", address,
                "gender", "MALE", "department_id", department(), "active", true,
                "start_date", LocalDate.of(2020, 1, 2), "created_date", LocalDateTime.now(),
                "updated_date", LocalDateTime.now());
    }

    /** Tài khoản mang vai trò cho trước, gắn với một nhân viên mới. */
    public Account account(String role) {
        return account(role, employee());
    }

    public Account accountWithoutEmployee(String role) {
        return account(role, (Long) null);
    }

    public Account account(String role, Long employeeId) {
        String username = unique(role.toLowerCase() + "_");
        long id = insert("users", "username", username, "email", username + "@test.local",
                "password", encoder.encode(PASSWORD), "role_id", roleId(role), "employee_id", employeeId,
                "locked", false);
        return new Account(id, username, PASSWORD, employeeId);
    }

    public long category() {
        return insert("categories", "name", unique("DM "));
    }

    public long product(long categoryId) {
        return insert("products", "code", unique("SP"), "name", unique("Hàng "), "category_id", categoryId,
                "unit", "cái", "buy_price", 1000, "sell_price", 2000, "stock", 50);
    }

    public long warehouse() {
        return insert("warehouses", "code", unique("K"), "name", unique("Kho "), "active", 1);
    }

    public long supplier() {
        return insert("suppliers", "code", unique("NCC"), "name", unique("NCC "));
    }

    public long customer() {
        return insert("customers", "name", unique("Khách "), "debt", 0);
    }

    public long balance(long warehouseId, long productId) {
        return insert("inventory_balances", "warehouse_id", warehouseId, "product_id", productId,
                "quantity", 50, "average_cost", 1000, "last_updated", LocalDateTime.now());
    }

    public long order(long customerId, long employeeId, long productId) {
        long id = insert("orders", "customer_id", customerId, "employee_id", employeeId, "status", "PENDING",
                "total", 4000, "paid_amount", 1000, "remaining_debt", 3000, "payment_status", "PARTIAL",
                "created_date", LocalDateTime.now());
        insert("order_items", "order_id", id, "product_id", productId, "quantity", 2, "price", 2000,
                "subtotal", 4000);
        return id;
    }

    /** Đơn một dòng hàng giá = tổng tiền; {@code paid}, {@code remaining} null là đơn của bản cũ. */
    public long order(long customerId, long employeeId, long productId, String status, long total, Long paid,
                      Long remaining) {
        long id = insert("orders", "customer_id", customerId, "employee_id", employeeId, "status", status,
                "total", total, "paid_amount", paid, "remaining_debt", remaining,
                "created_date", LocalDateTime.now());
        insert("order_items", "order_id", id, "product_id", productId, "quantity", 1, "price", total,
                "subtotal", total);
        return id;
    }

    public long payment(long orderId, long customerId, Long userId) {
        return insert("payments", "order_id", orderId, "customer_id", customerId, "created_by", userId,
                "amount", 1000, "payment_method", "CASH", "payment_date", LocalDateTime.now(),
                "created_date", LocalDateTime.now());
    }

    public long salary(long employeeId, Long userId) {
        return insert("salaries", "employee_id", employeeId, "created_by", userId, "month", 3, "year", 2025,
                "work_days", 22, "actual_work_days", 22, "leave_days", 0, "overtime_hours", 0,
                "overtime_pay", 0, "allowance", 0, "bonus", 0, "deduction", 0, "base_salary", 9000000,
                "total_salary", 9000000, "is_paid", false, "created_date", LocalDateTime.now(),
                "updated_date", LocalDateTime.now());
    }

    public long task(long employeeId, long assignerUserId) {
        return insert("tasks", "title", unique("Việc "), "assigned_to", employeeId, "assigned_by", assignerUserId,
                "status", "TODO", "priority", "LOW", "progress", 0,
                "deadline", LocalDateTime.now().plusDays(3), "created_date", LocalDateTime.now());
    }

    public long transaction(long warehouseId, long productId, Long supplierId, Long userId) {
        long id = insert("inventory_transactions", "warehouse_id", warehouseId, "supplier_id", supplierId,
                "created_by", userId, "transaction_code", "PN" + ThreadLocalRandom.current().nextInt(100_000, 900_000), "type", "IN", "reason", "PURCHASE",
                "status", "PENDING", "total_amount", 1000, "transaction_date", LocalDateTime.now(),
                "created_date", LocalDateTime.now());
        insert("inventory_transaction_items", "transaction_id", id, "product_id", productId, "quantity", 1,
                "unit_price", 1000, "subtotal", 1000);
        return id;
    }

    private long insert(String table, Object... columnsAndValues) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (int i = 0; i < columnsAndValues.length; i += 2) {
            row.put((String) columnsAndValues[i], columnsAndValues[i + 1]);
        }
        return new SimpleJdbcInsert(jdbc).withTableName(table)
                .usingColumns(row.keySet().toArray(String[]::new))
                .usingGeneratedKeyColumns("id")
                .executeAndReturnKey(row).longValue();
    }
}
