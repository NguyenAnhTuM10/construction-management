package com.example.construction_management.dto.response;

import com.example.construction_management.enums.StockStatus;
import com.example.construction_management.enums.OrderStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderSummaryResponse {
    private Long id;
    private Long customerId;
    private String customerName;
    private Long employeeId;
    private String employeeName;
    private BigDecimal total;
    private OrderStatus status;
    private String statusDescription;
    private LocalDateTime createdDate;
    private Integer itemCount;
    private BigDecimal paidAmount;
    private BigDecimal remainingDebt;
    private StockStatus stockStatus;
}