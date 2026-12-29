package com.example.construction_management.dto.response;

/** Một món thiếu hàng: cần bao nhiêu, còn lấy được bao nhiêu. */
public record StockShortage(Long productId, String productCode, String productName, long requested, int available) {
}
