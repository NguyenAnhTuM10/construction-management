package com.example.construction_management.inventory.application.dto;

import jakarta.validation.constraints.NotNull;

public record LinkOrderRequest(@NotNull(message = "Chọn đơn hàng để gắn phiếu") Long orderId) {
}
