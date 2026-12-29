package com.example.construction_management.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.Valid;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderUpdateRequest {

    private Long customerId;
    private Long employeeId;

    private List<@NotNull(message = "Dòng hàng không được để trống") @Valid OrderItemRequest> items;
}