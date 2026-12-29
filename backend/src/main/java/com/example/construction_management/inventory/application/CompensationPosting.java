package com.example.construction_management.inventory.application;

import com.example.construction_management.inventory.domain.InventoryTransaction;
import com.example.construction_management.entity.Order;
import com.example.construction_management.entity.OrderItem;
import com.example.construction_management.enums.StockStatus;
import com.example.construction_management.exception.BusinessException;
import com.example.construction_management.exception.ErrorCode;
import com.example.construction_management.inventory.domain.InventoryTransactionRepository;
import com.example.construction_management.inventory.domain.TransactionType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.stream.Collectors;

/** Phiếu bù cho đơn cũ đã giao mà thiếu phiếu xuất: hàng đã rời kho từ trước nên lấy từ phần chưa ai giữ. */
@Component
@RequiredArgsConstructor
class CompensationPosting implements SlipPosting {

    private final StockLedger ledger;
    private final InventoryTransactionRepository slips;

    @Override
    public boolean handles(InventoryTransaction slip) {
        return slip.getType() == TransactionType.OUT && slip.getOrder() != null
                && slip.getOrder().isDeliveredWithoutSlip();
    }

    @Override
    public void check(InventoryTransaction slip) {
        requireWithin(slip, remaining(slip.getOrder()));
    }

    @Override
    public void post(InventoryTransaction slip) {
        Order order = slip.getOrder();
        // Phiếu này chưa COMPLETED nên chưa nằm trong số đã xuất
        Map<Long, Long> remaining = remaining(order);
        ledger.issueUnreserved(StockSlip.of(slip), order.getId());
        StockSlip.linesOf(slip).forEach(line -> remaining.merge(line.productId(), -line.quantity(), Long::sum));
        if (remaining.values().stream().allMatch(quantity -> quantity <= 0)) {
            order.setStockStatus(StockStatus.ISSUED);
        }
    }

    /** Số trên đơn trừ tổng các phiếu xuất đã hoàn thành của đơn, theo sản phẩm. */
    private Map<Long, Long> remaining(Order order) {
        Map<Long, Long> remaining = order.getItems().stream()
                .collect(Collectors.groupingBy(item -> item.getProduct().getId(),
                        Collectors.summingLong(OrderItem::getQuantity)));
        for (Object[] issued : slips.sumIssuedByProduct(order.getId())) {
            remaining.computeIfPresent((Long) issued[0], (productId, quantity) -> quantity - (Long) issued[1]);
        }
        return remaining;
    }

    private static void requireWithin(InventoryTransaction slip, Map<Long, Long> remaining) {
        if (StockSlip.linesOf(slip).stream()
                .anyMatch(line -> line.quantity() > remaining.getOrDefault(line.productId(), 0L))) {
            throw new BusinessException(ErrorCode.SLIP_EXCEEDS_ORDER);
        }
    }
}
