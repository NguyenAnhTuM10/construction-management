package com.example.construction_management.inventory.application;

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
}
