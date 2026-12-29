package com.example.construction_management.inventory;

import com.example.construction_management.support.StockApiTest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** AC G1: bán hàng và kế toán không tạo, không hoàn thành phiếu; bảng quyền đầy đủ do PermissionSweepTest kiểm. */
class StockPermissionTest extends StockApiTest {

    @ParameterizedTest
    @ValueSource(strings = {"SALE", "ACCOUNTANT", "USER"})
    void onlyWarehouseStaffAndAdminWriteStockSlips(String role) {
        long product = stocked(10);
        long pending = slip("OUT", "ADJUST", null, warehouse, line(product, 1));
        String token = tokenFor(role);

        assertRefusedWithoutChange(403, 3002, () -> api.post("/inventory/transactions", token,
                slipBody("IN", "PURCHASE", null, warehouse, line(product, 1))));
        assertRefusedWithoutChange(403, 3002,
                () -> api.post("/inventory/transactions/" + pending + "/complete", token, null));
    }
}
