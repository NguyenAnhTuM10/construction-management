package com.example.construction_management.inventory.application;

import com.example.construction_management.inventory.domain.InventoryTransaction;
import com.example.construction_management.exception.BusinessException;
import com.example.construction_management.exception.ErrorCode;
import com.example.construction_management.inventory.domain.TransactionReason;
import com.example.construction_management.inventory.domain.TransactionType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Phiếu xuất không gắn đơn: trả nhà cung cấp, điều chỉnh. Chỉ lấy được phần chưa ai giữ (BR-K6). */
@Component
@RequiredArgsConstructor
class UnreservedIssuePosting implements SlipPosting {

    private final StockLedger ledger;

    @Override
    public boolean handles(InventoryTransaction slip) {
        return slip.getType() == TransactionType.OUT && slip.getOrder() == null;
    }

    @Override
    public void check(InventoryTransaction slip) {
        if (slip.getReason() == TransactionReason.SALE) {
            throw new BusinessException(ErrorCode.SALE_SLIP_NEEDS_ORDER);
        }
    }

    @Override
    public void post(InventoryTransaction slip) {
        ledger.issueUnreserved(StockSlip.of(slip), null);
    }
}
