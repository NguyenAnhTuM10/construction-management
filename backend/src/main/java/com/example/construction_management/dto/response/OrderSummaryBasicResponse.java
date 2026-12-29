package com.example.construction_management.dto.response;

import com.example.construction_management.enums.StockStatus;
import com.example.construction_management.enums.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Dòng danh sách đơn không kèm tiền đã thu và công nợ. */
public record OrderSummaryBasicResponse(
        Long id,
        Long customerId,
        String customerName,
        Long employeeId,
        String employeeName,
        BigDecimal total,
        OrderStatus status,
        String statusDescription,
        LocalDateTime createdDate,
        Integer itemCount,
        StockStatus stockStatus) {

    public static OrderSummaryBasicResponse from(OrderSummaryResponse order) {
        return new OrderSummaryBasicResponse(
                order.getId(), order.getCustomerId(), order.getCustomerName(),
                order.getEmployeeId(), order.getEmployeeName(), order.getTotal(),
                order.getStatus(), order.getStatusDescription(), order.getCreatedDate(), order.getItemCount(),
                order.getStockStatus());
    }
}
