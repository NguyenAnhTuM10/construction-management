package com.example.construction_management.service;



import com.example.construction_management.dto.request.OrderCreateRequest;
import com.example.construction_management.dto.request.OrderItemRequest;
import com.example.construction_management.dto.request.OrderStatusUpdateRequest;
import com.example.construction_management.dto.request.OrderUpdateRequest;
import com.example.construction_management.dto.response.OrderResponse;
import com.example.construction_management.dto.response.OrderSummaryResponse;
import com.example.construction_management.entity.*;
import com.example.construction_management.enums.OrderStatus;
import com.example.construction_management.enums.StockStatus;
import com.example.construction_management.exception.BusinessException;
import com.example.construction_management.exception.ErrorCode;
import com.example.construction_management.mapper.OrderMapper;
import com.example.construction_management.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Service xử lý business logic cho Order
 */
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class OrderService {

    /** Sức chứa của các cột tiền DECIMAL(12,2). */
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999.99");

    private final OrderRepository orderRepository;
    private final CustomerRepository customerRepository;
    private final PaymentRepository paymentRepository;
    private final OrderEmployeeResolver orderEmployees;
    private final ProductRepository productRepository;
    private final OrderMapper orderMapper;
    private final OrderStock orderStock;

    /**
     * Lấy tất cả đơn hàng (summary)
     */
    @Transactional(readOnly = true)
    public List<OrderSummaryResponse> getAllOrders() {
        log.info("Getting all orders");
        List<Order> orders = orderRepository.findAll();
        return orderMapper.toSummaryResponseList(orders);
    }

    /**
     * Lấy chi tiết đơn hàng theo ID
     */
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long id) {
        log.info("Getting order by id: {}", id);
        Order order = findOrderById(id);
        OrderResponse response = orderMapper.toResponse(order);
        if (order.getStockStatus() == StockStatus.REJECTED) {
            response.setShortages(orderStock.shortagesOf(order));
        }
        return response;
    }

    /**
     * Lấy đơn hàng theo khách hàng
     */
    @Transactional(readOnly = true)
    public List<OrderSummaryResponse> getOrdersByCustomer(Long customerId) {
        log.info("Getting orders by customer: {}", customerId);
        List<Order> orders = orderRepository.findByCustomerId(customerId);
        return orderMapper.toSummaryResponseList(orders);
    }

    /**
     * Lấy đơn hàng theo nhân viên
     */
    @Transactional(readOnly = true)
    public List<OrderSummaryResponse> getOrdersByEmployee(Long employeeId) {
        log.info("Getting orders by employee: {}", employeeId);
        List<Order> orders = orderRepository.findByEmployeeId(employeeId);
        return orderMapper.toSummaryResponseList(orders);
    }

    /**
     * Lấy đơn hàng theo trạng thái
     */
    @Transactional(readOnly = true)
    public List<OrderSummaryResponse> getOrdersByStatus(OrderStatus status) {
        log.info("Getting orders by status: {}", status);
        List<Order> orders = orderRepository.findByStatus(status);
        return orderMapper.toSummaryResponseList(orders);
    }

    /**
     * Lấy đơn hàng theo khoảng thời gian
     */
    @Transactional(readOnly = true)
    public List<OrderSummaryResponse> getOrdersByDateRange(LocalDateTime start, LocalDateTime end) {
        log.info("Getting orders between {} and {}", start, end);
        List<Order> orders = orderRepository.findByCreatedDateBetween(start, end);
        return orderMapper.toSummaryResponseList(orders);
    }

    /**
     * Tạo đơn hàng mới và giữ hàng cho nó. Thiếu một món thì không lưu đơn.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public OrderResponse createOrder(OrderCreateRequest request) {
        Order order = Order.builder()
                .customer(findCustomer(request.getCustomerId()))
                .employee(orderEmployees.forNewOrder(request.getEmployeeId()))
                .status(OrderStatus.PENDING)
                .createdDate(LocalDateTime.now())
                .build();
        BigDecimal total = replaceItems(order, request.getItems());
        order.setTotal(total);
        order.setRemainingDebt(total);

        // Lượt giữ hàng trỏ tới đơn nên đơn phải có mặt trong database trước
        orderRepository.saveAndFlush(order);
        orderStock.reserve(order);

        log.info("Order created successfully with id: {}", order.getId());
        return orderMapper.toResponse(order);
    }

    /**
     * Cập nhật đơn hàng đang chờ xác nhận. Đổi dòng hàng thì giữ lại hàng theo số mới.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public OrderResponse updateOrder(Long id, OrderUpdateRequest request) {
        Order order = lockOrder(id);

        if (order.getStatus() != OrderStatus.PENDING) {
            throw new BusinessException(ErrorCode.BUSINESS_ERROR);
        }

        if (request.getCustomerId() != null) {
            order.setCustomer(findCustomer(request.getCustomerId()));
        }
        orderEmployees.chosenByCaller(request.getEmployeeId()).ifPresent(order::setEmployee);

        if (request.getItems() != null && !request.getItems().isEmpty()) {
            requireNothingIssued(order);
            order.setTotal(replaceItems(order, request.getItems()));
            // Tổng tiền đổi thì số còn nợ của đơn phải tính lại
            order.updatePaymentStatus();
            orderRepository.flush();
            orderStock.replace(order);
        }

        log.info("Order updated successfully: {}", id);
        return orderMapper.toResponse(order);
    }

    /**
     * Cập nhật trạng thái đơn hàng. Hủy bằng đường này cũng bỏ giữ hàng như cancelOrder.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public OrderResponse updateOrderStatus(Long id, OrderStatusUpdateRequest request) {
        Order order = lockOrder(id);
        OrderStatus next = request.getStatus();

        requireNextStep(order.getStatus(), next);
        if (next == OrderStatus.CANCELLED) {
            cancel(order);
        } else {
            requireStockFor(next, order);
            order.setStatus(next);
        }

        log.info("Order {} moved to {}", id, next);
        return orderMapper.toResponse(order);
    }

    /**
     * Hủy đơn hàng
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public OrderResponse cancelOrder(Long id) {
        Order order = lockOrder(id);
        requireNextStep(order.getStatus(), OrderStatus.CANCELLED);
        cancel(order);

        log.info("Order cancelled successfully: {}", id);
        return orderMapper.toResponse(order);
    }

    /**
     * Giữ lại hàng cho đơn của bản cũ bị thiếu hàng, sau khi kho đã nhập thêm.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public OrderResponse reserveStock(Long id) {
        Order order = lockOrder(id);
        if (order.getStockStatus() != StockStatus.REJECTED) {
            throw new BusinessException(ErrorCode.ORDER_STOCK_NOT_REJECTED);
        }
        orderStock.reserve(order);
        return orderMapper.toResponse(order);
    }

    /**
     * Xóa đơn hàng (chỉ khi status = CANCELLED)
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteOrder(Long id) {
        Order order = lockOrder(id);

        if (order.getStatus() != OrderStatus.CANCELLED) {
            throw new BusinessException(ErrorCode.BUSINESS_ERROR);
        }
        if (paymentRepository.existsByOrderId(id)) {
            throw new BusinessException(ErrorCode.ORDER_HAS_PAYMENTS);
        }

        orderRepository.delete(order);
        log.info("Order deleted successfully: {}", id);
    }

    private void cancel(Order order) {
        requireNothingIssued(order);
        orderStock.release(order);
        order.setStatus(OrderStatus.CANCELLED);
    }

    /** Thay toàn bộ dòng hàng của đơn và trả về tổng tiền mới. */
    private BigDecimal replaceItems(Order order, List<OrderItemRequest> requests) {
        order.getItems().clear();
        BigDecimal total = BigDecimal.ZERO;
        for (OrderItemRequest request : requests) {
            Product product = productRepository.findById(request.getProductId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));
            BigDecimal subtotal = request.getPrice().multiply(BigDecimal.valueOf(request.getQuantity()));
            order.getItems().add(OrderItem.builder()
                    .order(order)
                    .product(product)
                    .quantity(request.getQuantity())
                    .price(request.getPrice())
                    .subtotal(subtotal)
                    .build());
            total = total.add(subtotal);
        }
        // Mọi dòng đều dương nên tổng vừa thì từng dòng cũng vừa
        if (total.compareTo(MAX_AMOUNT) > 0) {
            throw new BusinessException(ErrorCode.ORDER_AMOUNT_TOO_LARGE);
        }
        return total;
    }

    private Customer findCustomer(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.CUSTOMER_NOT_FOUND));
    }

    private Order findOrderById(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    /** Mọi thao tác ghi khóa dòng đơn trước tiên, để hai người sửa, hủy, xuất cùng một đơn phải lần lượt. */
    private Order lockOrder(Long id) {
        return orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private void requireNothingIssued(Order order) {
        if (orderStock.hasIssued(order)) {
            throw new BusinessException(ErrorCode.ORDER_ALREADY_ISSUED);
        }
    }

    /** BR-D1: xác nhận và xử lý cần đã giữ hàng; giao hàng cần kho đã xuất đủ. */
    private void requireStockFor(OrderStatus next, Order order) {
        StockStatus stock = order.getStockStatus();
        if (next == OrderStatus.SHIPPING && stock != StockStatus.ISSUED) {
            throw new BusinessException(ErrorCode.ORDER_NOT_FULLY_ISSUED);
        }
        boolean holdsStock = stock == StockStatus.RESERVED || stock == StockStatus.ISSUED;
        if ((next == OrderStatus.CONFIRMED || next == OrderStatus.PROCESSING) && !holdsStock) {
            throw new BusinessException(ErrorCode.ORDER_STOCK_NOT_RESERVED);
        }
    }

    /** PENDING -> CONFIRMED -> PROCESSING -> SHIPPING -> COMPLETED; chỉ hủy được khi PENDING hoặc CONFIRMED (BR-D2). */
    private void requireNextStep(OrderStatus current, OrderStatus next) {
        boolean valid = switch (current) {
            case PENDING -> next == OrderStatus.CONFIRMED || next == OrderStatus.CANCELLED;
            case CONFIRMED -> next == OrderStatus.PROCESSING || next == OrderStatus.CANCELLED;
            case PROCESSING -> next == OrderStatus.SHIPPING;
            case SHIPPING -> next == OrderStatus.COMPLETED;
            case COMPLETED, CANCELLED -> false;
        };
        if (!valid) {
            throw new BusinessException(ErrorCode.BUSINESS_ERROR);
        }
    }
}
