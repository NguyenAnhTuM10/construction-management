package com.example.construction_management.inventory.application;

import com.example.construction_management.inventory.domain.InventoryTransaction;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Phiếu xuất không gắn đơn: trả nhà cung cấp, điều chỉnh. Chỉ lấy được phần chưa ai giữ (BR-K6). */
@Component
@RequiredArgsConstructor
class UnreservedIssuePosting implements SlipPosting {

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
