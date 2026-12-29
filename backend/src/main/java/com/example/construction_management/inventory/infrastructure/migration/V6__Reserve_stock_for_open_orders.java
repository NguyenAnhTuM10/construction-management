package com.example.construction_management.inventory.infrastructure.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.stereotype.Component;

/** Giữ hàng cho đơn đang mở và điền stock_status cho mọi đơn cũ (AC E3, E4). Không gọi lớp của ứng dụng: migration phải chạy y như cũ dù code sau này đổi. */
@Component
@SuppressWarnings("java:S101") // Flyway đọc số phiên bản từ tên lớp
class V6__Reserve_stock_for_open_orders extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        // 1c: chưa làm
    }
}
