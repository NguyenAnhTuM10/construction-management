package com.example.construction_management.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.example.construction_management.enums.StockStatus;
import com.example.construction_management.enums.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Đơn hàng không kèm tiền đã thu và công nợ. */
public record OrderBasicResponse(
        Long id,
        Long customerId,
        String customerName,
        Long employeeId,
        String employeeName,
        BigDecimal total,
        OrderStatus status,
        String statusDescription,
        LocalDateTime createdDate,
        List<OrderItemResponse> items,
        StockStatus stockStatus,
        @JsonInclude(JsonInclude.Include.NON_NULL) List<StockShortage> shortages) {

    public static OrderBasicResponse from(OrderResponse order) {
        return new OrderBasicResponse(
                order.getId(), order.getCustomerId(), order.getCustomerName(),
                order.getEmployeeId(), order.getEmployeeName(), order.getTotal(),
                order.getStatus(), order.getStatusDescription(), order.getCreatedDate(), order.getItems(),
                order.getStockStatus(), order.getShortages());
    }
}
