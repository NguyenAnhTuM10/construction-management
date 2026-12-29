package com.example.construction_management.inventory.application;

import com.example.construction_management.inventory.domain.InventoryTransaction;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Phiếu xuất cho đơn đang xử lý: lấy phần đơn đã giữ, xuất đủ thì đơn thành ISSUED (BR-K5). */
@Component
@RequiredArgsConstructor
class OrderIssuePosting implements SlipPosting {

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
