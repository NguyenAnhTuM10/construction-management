package com.example.construction_management.inventory.application;

import com.example.construction_management.inventory.domain.InventoryTransaction;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Phiếu nhập. Không gắn được với đơn vì chưa có luồng khách trả hàng. */
@Component
@RequiredArgsConstructor
class ReceiptPosting implements SlipPosting {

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
