package com.example.construction_management.inventory.application;

import com.example.construction_management.inventory.domain.InventoryTransaction;
import com.example.construction_management.entity.Order;
import com.example.construction_management.enums.OrderStatus;
import com.example.construction_management.enums.StockStatus;
import com.example.construction_management.exception.BusinessException;
import com.example.construction_management.exception.ErrorCode;
import com.example.construction_management.inventory.domain.TransactionType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

/** Phiếu xuất cho đơn đang xử lý: lấy phần đơn đã giữ, xuất đủ thì đơn thành ISSUED (BR-K5). */
@Component
@RequiredArgsConstructor
class OrderIssuePosting implements SlipPosting {

    private final StockLedger ledger;

    @Override
    public boolean handles(InventoryTransaction slip) {
        return slip.getType() == TransactionType.OUT && slip.getOrder() != null
                && !slip.getOrder().isDeliveredWithoutSlip();
    }

    @Override
    public void check(InventoryTransaction slip) {
        StockSlip.requireSale(slip);
        Order order = slip.getOrder();
        boolean holdsStock = order.getStockStatus() == StockStatus.RESERVED
                || order.getStockStatus() == StockStatus.ISSUED;
        if (order.getStatus() != OrderStatus.PROCESSING || !holdsStock) {
            throw new BusinessException(ErrorCode.ORDER_NOT_READY_TO_ISSUE);
        }
        // Đơn đang giữ bao nhiêu thì còn phải xuất bấy nhiêu
        Map<Long, Integer> held = ledger.held(order.getId());
        if (StockSlip.linesOf(slip).stream()
                .anyMatch(line -> line.quantity() > held.getOrDefault(line.productId(), 0))) {
            throw new BusinessException(ErrorCode.SLIP_EXCEEDS_ORDER);
        }
    }

    @Override
    public void post(InventoryTransaction slip) {
        Order order = slip.getOrder();
        ledger.issueReserved(StockSlip.of(slip), order.getId());
        if (ledger.held(order.getId()).isEmpty()) {
            order.setStockStatus(StockStatus.ISSUED);
        }
    }
}
