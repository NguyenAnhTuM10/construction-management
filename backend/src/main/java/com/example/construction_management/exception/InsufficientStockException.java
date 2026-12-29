package com.example.construction_management.exception;

import com.example.construction_management.dto.response.StockShortage;

import java.util.List;
import java.util.Map;

/** Thiếu hàng, kèm mọi món thiếu để người dùng sửa một lần. */
public class InsufficientStockException extends BusinessException {

    public InsufficientStockException(List<StockShortage> shortages) {
        super(ErrorCode.INSUFFICIENT_STOCK, ErrorCode.INSUFFICIENT_STOCK.getMessage(), Map.of("shortages", shortages));
    }
}
