package com.example.construction_management.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.example.construction_management.enums.StockStatus;
import com.example.construction_management.enums.OrderStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderResponse {
    private Long id;
    private Long customerId;
    private String customerName;
    private Long employeeId;
    private String employeeName;
    private BigDecimal total;
    private OrderStatus status;
    private String statusDescription;
    private LocalDateTime createdDate;
    private List<OrderItemResponse> items;


    private BigDecimal paidAmount;
    private BigDecimal remainingDebt;
    private String paymentStatus;
    private Integer paymentCount;
    private StockStatus stockStatus;
    /** Chỉ có khi đơn REJECTED. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<StockShortage> shortages;
}