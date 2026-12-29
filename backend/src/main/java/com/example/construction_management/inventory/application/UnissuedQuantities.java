package com.example.construction_management.inventory.application;

import com.example.construction_management.inventory.domain.InventoryTransaction;
import com.example.construction_management.exception.BusinessException;
import com.example.construction_management.exception.ErrorCode;
import com.example.construction_management.entity.Order;
import com.example.construction_management.inventory.domain.InventoryTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.TreeMap;

/** Số của từng sản phẩm trên đơn mà chưa có phiếu xuất hoàn thành nào lo. */
@Component
@RequiredArgsConstructor
public class UnissuedQuantities {

    private final InventoryTransactionRepository slips;

    /** Đã cộng các dòng trùng, xếp theo productId; món đã xuất đủ không có trong kết quả. */
    public Map<Long, Long> of(Order order) {
        Map<Long, Long> quantities = new TreeMap<>();
        order.getItems().forEach(item ->
                quantities.merge(item.getProduct().getId(), item.getQuantity().longValue(), Long::sum));
        for (Object[] issued : slips.sumIssuedByProduct(order.getId())) {
            quantities.computeIfPresent((Long) issued[0], (productId, quantity) -> quantity - (Long) issued[1]);
        }
        // Dòng hàng không dương của dữ liệu cũ cũng rơi ở đây
        quantities.values().removeIf(quantity -> quantity <= 0);
        return quantities;
    }

    /** Phần còn lại nếu tính thêm một phiếu chưa được đếm. */
    public Map<Long, Long> after(Order order, InventoryTransaction slip) {
        Map<Long, Long> quantities = of(order);
        StockSlip.linesOf(slip).forEach(line -> quantities.computeIfPresent(line.productId(),
                (productId, quantity) -> quantity > line.quantity() ? quantity - line.quantity() : null));
        return quantities;
    }

    /** Phiếu chỉ được chứa món còn phải xuất của đơn, và không vượt số còn phải xuất. */
    public void requireCovering(Order order, InventoryTransaction slip) {
        Map<Long, Long> quantities = of(order);
        if (StockSlip.linesOf(slip).stream()
                .anyMatch(line -> line.quantity() > quantities.getOrDefault(line.productId(), 0L))) {
            throw new BusinessException(ErrorCode.SLIP_EXCEEDS_ORDER);
        }
    }
}
