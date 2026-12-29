package com.example.construction_management.inventory.application.dto;

/** Sản phẩm có số tồn không khớp giữa bảng tồn, các kho, lượt giữ và sổ biến động. Bình thường danh sách này rỗng. */
public record StockMismatch(Long productId, String productCode, String productName, long onHand, long warehouseTotal,
                            long movementTotal, long reserved, long heldTotal, long reservedMovementTotal) {
}
