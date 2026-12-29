package com.example.construction_management.inventory.application.dto;

import com.example.construction_management.enums.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Đơn còn hàng phải xuất, mỗi sản phẩm một dòng (đã cộng các dòng trùng), xếp theo productId. */
public record OrderToIssue(Long orderId, String customerName, OrderStatus status, LocalDateTime createdDate,
                           List<Item> items) {

    /**
     * {@code pending} là số nằm trong phiếu đã lập mà chưa hoàn thành, vẫn tính trong {@code remaining}.
     * {@code unitPrice} là giá trên đơn; sản phẩm có nhiều dòng khác giá thì lấy giá bình quân, làm tròn hai số lẻ.
     */
    public record Item(Long productId, String productCode, String productName, String unit, long ordered, long issued,
                       long remaining, long pending, BigDecimal unitPrice) {
    }
}
