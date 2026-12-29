package com.example.construction_management.inventory.application;

/** Số lượng của một sản phẩm, đã cộng các dòng trùng. Kiểu long vì tổng nhiều dòng có thể vượt int. */
public record StockLine(long productId, long quantity) {
}
