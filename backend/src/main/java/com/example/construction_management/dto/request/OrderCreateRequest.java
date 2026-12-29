package com.example.construction_management.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderCreateRequest {

    @NotNull(message = "ID khách hàng không được để trống")
    private Long customerId;

    /** Chỉ ADMIN được chọn; vai trò khác luôn là nhân viên của chính mình. */
    private Long employeeId;

    @NotEmpty(message = "Danh sách sản phẩm không được để trống")
    private List<@NotNull(message = "Dòng hàng không được để trống") @Valid OrderItemRequest> items;
}