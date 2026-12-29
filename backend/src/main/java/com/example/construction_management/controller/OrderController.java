package com.example.construction_management.controller;

import com.example.construction_management.shared.security.AllowedRoles;
import com.example.construction_management.shared.security.RoleName;
import com.example.construction_management.dto.ApiResponse;

import com.example.construction_management.dto.request.OrderCreateRequest;
import com.example.construction_management.dto.request.OrderStatusUpdateRequest;
import com.example.construction_management.dto.request.OrderUpdateRequest;
import com.example.construction_management.dto.response.OrderBasicResponse;
import com.example.construction_management.dto.response.OrderResponse;
import com.example.construction_management.dto.response.OrderSummaryBasicResponse;
import com.example.construction_management.shared.security.CurrentUser;
import com.example.construction_management.dto.response.OrderSummaryResponse;
import com.example.construction_management.enums.OrderStatus;
import com.example.construction_management.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * REST Controller cho Order
 */
@RestController
@AllowedRoles(RoleName.ADMIN)
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final CurrentUser currentUser;

    /**
     * Lấy tất cả đơn hàng
     * GET /api/orders
     */
    @AllowedRoles({RoleName.ADMIN, RoleName.SALE, RoleName.ACCOUNTANT, RoleName.WAREHOUSE})
    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<List<?>> getAllOrders() {
        List<OrderSummaryResponse> orders = orderService.getAllOrders();
        return ApiResponse.success(visibleToCaller(orders), "Lấy danh sách đơn hàng thành công");
    }

    /**
     * Lấy chi tiết đơn hàng theo ID
     * GET /api/orders/{id}
     */
    @AllowedRoles({RoleName.ADMIN, RoleName.SALE, RoleName.ACCOUNTANT, RoleName.WAREHOUSE})
    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<Object> getOrderById(@PathVariable Long id) {
        OrderResponse full = orderService.getOrderById(id);
        // Mặc định là bản không có tiền đã thu và công nợ
        Object order = seesPayments()
                ? full
                : OrderBasicResponse.from(full);
        return ApiResponse.success(order, "Lấy thông tin đơn hàng thành công");
    }

    /**
     * Lấy đơn hàng theo khách hàng
     * GET /api/orders/customer/{customerId}
     */
    @AllowedRoles({RoleName.ADMIN, RoleName.SALE, RoleName.ACCOUNTANT, RoleName.WAREHOUSE})
    @GetMapping("/customer/{customerId}")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<List<?>> getOrdersByCustomer(
            @PathVariable Long customerId) {
        List<OrderSummaryResponse> orders = orderService.getOrdersByCustomer(customerId);
        return ApiResponse.success(visibleToCaller(orders), "Lấy đơn hàng theo khách hàng thành công");
    }

    /**
     * Lấy đơn hàng theo nhân viên
     * GET /api/orders/employee/{employeeId}
     */
    @AllowedRoles({RoleName.ADMIN, RoleName.SALE, RoleName.ACCOUNTANT, RoleName.WAREHOUSE})
    @GetMapping("/employee/{employeeId}")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<List<?>> getOrdersByEmployee(
            @PathVariable Long employeeId) {
        List<OrderSummaryResponse> orders = orderService.getOrdersByEmployee(employeeId);
        return ApiResponse.success(visibleToCaller(orders), "Lấy đơn hàng theo nhân viên thành công");
    }

    /**
     * Lấy đơn hàng theo trạng thái
     * GET /api/orders/status/{status}
     */
    @AllowedRoles({RoleName.ADMIN, RoleName.SALE, RoleName.ACCOUNTANT, RoleName.WAREHOUSE})
    @GetMapping("/status/{status}")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<List<?>> getOrdersByStatus(
            @PathVariable OrderStatus status) {
        List<OrderSummaryResponse> orders = orderService.getOrdersByStatus(status);
        return ApiResponse.success(visibleToCaller(orders), "Lấy đơn hàng theo trạng thái thành công");
    }

    /**
     * Lấy đơn hàng theo khoảng thời gian
     * GET /api/orders/date-range?start=2024-01-01T00:00:00&end=2024-12-31T23:59:59
     */
    @AllowedRoles({RoleName.ADMIN, RoleName.SALE, RoleName.ACCOUNTANT, RoleName.WAREHOUSE})
    @GetMapping("/date-range")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<List<?>> getOrdersByDateRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end) {
        List<OrderSummaryResponse> orders = orderService.getOrdersByDateRange(start, end);
        return ApiResponse.success(visibleToCaller(orders), "Lấy đơn hàng theo thời gian thành công");
    }

    /**
     * Tạo đơn hàng mới
     * POST /api/orders
     */
    @AllowedRoles({RoleName.ADMIN, RoleName.SALE})
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<OrderResponse> createOrder(
            @Valid @RequestBody OrderCreateRequest request) {
        OrderResponse order = orderService.createOrder(request);
        return ApiResponse.success(order, "Tạo đơn hàng thành công");
    }

    /**
     * Cập nhật đơn hàng
     * PUT /api/orders/{id}
     */
    @AllowedRoles({RoleName.ADMIN, RoleName.SALE})
    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<OrderResponse> updateOrder(
            @PathVariable Long id,
            @Valid @RequestBody OrderUpdateRequest request) {
        OrderResponse order = orderService.updateOrder(id, request);
        return ApiResponse.success(order, "Cập nhật đơn hàng thành công");
    }

    /**
     * Cập nhật trạng thái đơn hàng
     * PATCH /api/orders/{id}/status
     */
    @PatchMapping("/{id}/status")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<OrderResponse> updateOrderStatus(
            @PathVariable Long id,
            @Valid @RequestBody OrderStatusUpdateRequest request) {
        OrderResponse order = orderService.updateOrderStatus(id, request);
        return ApiResponse.success(order, "Cập nhật trạng thái đơn hàng thành công");
    }

    /**
     * Hủy đơn hàng
     * POST /api/orders/{id}/cancel
     */
    @AllowedRoles({RoleName.ADMIN, RoleName.SALE})
    @PostMapping("/{id}/cancel")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<OrderResponse> cancelOrder(@PathVariable Long id) {
        OrderResponse order = orderService.cancelOrder(id);
        return ApiResponse.success(order, "Hủy đơn hàng thành công");
    }

    /**
     * Giữ lại hàng cho đơn REJECTED (đơn của bản cũ không đủ hàng để giữ)
     * POST /api/orders/{id}/reserve
     */
    @AllowedRoles({RoleName.ADMIN, RoleName.SALE})
    @PostMapping("/{id}/reserve")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<OrderResponse> reserveStock(@PathVariable Long id) {
        OrderResponse order = orderService.reserveStock(id);
        return ApiResponse.success(order, "Đã giữ hàng cho đơn");
    }

    /**
     * Xóa đơn hàng (chỉ khi đã hủy)
     * DELETE /api/orders/{id}
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<Void> deleteOrder(@PathVariable Long id) {
        orderService.deleteOrder(id);
        return ApiResponse.success("Xóa đơn hàng thành công");
    }

    private List<?> visibleToCaller(List<OrderSummaryResponse> orders) {
        return seesPayments() ? orders : orders.stream().map(OrderSummaryBasicResponse::from).toList();
    }

    private boolean seesPayments() {
        return currentUser.hasAnyRole(RoleName.ADMIN, RoleName.SALE, RoleName.ACCOUNTANT);
    }
}
