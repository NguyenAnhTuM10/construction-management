package com.example.construction_management.inventory.infrastructure.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.stereotype.Component;

/** Dừng nâng cấp trước khi đổi schema nếu kho nào đó đang có số âm, và nói rõ kho, sản phẩm, số lượng (AC E5). */
@Component
@SuppressWarnings("java:S101") // Flyway đọc số phiên bản từ tên lớp
class V4__Refuse_negative_stock extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        // 1c: chưa làm
    }
}
