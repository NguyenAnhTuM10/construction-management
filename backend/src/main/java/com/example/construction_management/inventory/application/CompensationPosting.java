package com.example.construction_management.inventory.application;

import com.example.construction_management.inventory.domain.InventoryTransaction;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Phiếu bù cho đơn cũ đã giao mà thiếu phiếu xuất: hàng đã rời kho từ trước nên lấy từ phần chưa ai giữ. */
@Component
@RequiredArgsConstructor
class CompensationPosting implements SlipPosting {

    private final StockLedger ledger;

    @Override
    public boolean handles(InventoryTransaction slip) {
        throw new UnsupportedOperationException("1c");
    }

    @Override
    public void check(InventoryTransaction slip) {
        throw new UnsupportedOperationException("1c");
    }

    @Override
    public void post(InventoryTransaction slip) {
        throw new UnsupportedOperationException("1c");
    }
}
