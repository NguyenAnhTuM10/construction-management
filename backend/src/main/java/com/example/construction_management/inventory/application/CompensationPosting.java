package com.example.construction_management.inventory.application;

import com.example.construction_management.inventory.domain.InventoryTransaction;
import com.example.construction_management.entity.Order;
import com.example.construction_management.enums.StockStatus;
import com.example.construction_management.inventory.domain.TransactionType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Phiếu bù cho đơn cũ đã giao mà thiếu phiếu xuất: hàng đã rời kho từ trước nên lấy từ phần chưa ai giữ. */
@Component
@RequiredArgsConstructor
class CompensationPosting implements SlipPosting {

    private final StockLedger ledger;
    private final UnissuedQuantities unissued;

    @Override
    public boolean handles(InventoryTransaction slip) {
        return slip.getType() == TransactionType.OUT && slip.getOrder() != null
                && slip.getOrder().isDeliveredWithoutSlip();
    }

    @Override
    public void check(InventoryTransaction slip) {
        StockSlip.requireSale(slip);
        unissued.requireCovering(slip.getOrder(), slip);
    }

    @Override
    public void post(InventoryTransaction slip) {
        Order order = slip.getOrder();
        ledger.issueUnreserved(StockSlip.of(slip), order.getId());
        // Phiếu này chưa COMPLETED nên phải tự trừ phần của nó
        if (unissued.after(order, slip).isEmpty()) {
            order.setStockStatus(StockStatus.ISSUED);
        }
    }
}
