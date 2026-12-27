package com.example.construction_management.support;

/** Mỗi loại tài nguyên một dòng thật, liên kết với nhau, để gọi mọi API đọc. */
public record Dataset(long department, long employee, long category, long product, long warehouse, long supplier,
                      long customer, long order, long payment, long salary, long transaction, Account owner) {

    public static Dataset create(TestData data) {
        Account owner = data.account("ADMIN");
        long employee = owner.employeeId();
        long department = data.department();
        long category = data.category();
        long product = data.product(category);
        long warehouse = data.warehouse();
        data.balance(warehouse, product);
        long supplier = data.supplier();
        long customer = data.customer();
        long order = data.order(customer, employee, product);
        return new Dataset(department, employee, category, product, warehouse, supplier, customer, order,
                data.payment(order, customer, owner.id()), data.salary(employee, owner.id()),
                data.transaction(warehouse, product, supplier, owner.id()), owner);
    }

    /** Đổi mẫu đường dẫn GET trong bảng quyền thành đường dẫn thật, kèm tham số bắt buộc. */
    public String url(String pattern, long taskId, long userId) {
        String path = pattern
                .replace("{employeeId}", "" + employee)
                .replace("{customerId}", "" + customer)
                .replace("{productId}", "" + product)
                .replace("{warehouseId}", "" + warehouse)
                .replace("{orderId}", "" + order)
                .replace("{type}", "IN");
        if (path.contains("{status}")) {
            path = path.replace("{status}", path.startsWith("/tasks") ? "TODO" : "PENDING");
        }
        if (path.contains("{id}")) {
            long id = switch (path.split("/")[1]) {
                case "admin" -> userId;
                case "categories" -> category;
                case "customers" -> customer;
                case "departments" -> department;
                case "inventory" -> transaction;
                case "orders" -> order;
                case "payments" -> payment;
                case "products" -> product;
                case "salaries" -> salary;
                case "suppliers" -> supplier;
                case "tasks" -> taskId;
                case "warehouses" -> warehouse;
                default -> throw new AssertionError("Chưa biết id cho " + pattern);
            };
            path = path.replace("{id}", "" + id);
        }
        return path + switch (pattern) {
            case "/orders/date-range", "/payments/date-range", "/inventory/transactions/date-range" ->
                    "?start=2000-01-01T00:00:00&end=2100-01-01T00:00:00";
            case "/salaries/period" -> "?month=3&year=2025";
            case "/reports/revenue" -> "?year=2025&month=3";
            case "/reports/revenue/monthly" -> "?year=2025";
            default -> "";
        };
    }
}
