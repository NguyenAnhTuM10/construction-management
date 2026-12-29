package com.example.construction_management.inventory.application;

import com.example.construction_management.inventory.domain.InventoryTransaction;

import java.math.BigDecimal;
import java.util.List;

/** Phần của phiếu kho mà sổ tồn cần: mỗi sản phẩm một dòng, xếp theo productId tăng dần. */
public record StockSlip(long transactionId, long warehouseId, List<Line> lines) {

    /** {@code value} là tổng tiền của các dòng cùng sản phẩm, dùng để tính giá vốn bình quân. */
    public record Line(long productId, long quantity, BigDecimal value) {
    }

    public static StockSlip of(InventoryTransaction slip) {
        throw new UnsupportedOperationException("1c");
    }
}
