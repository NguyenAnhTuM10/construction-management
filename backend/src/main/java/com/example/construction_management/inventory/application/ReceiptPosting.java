package com.example.construction_management.inventory.application;

import com.example.construction_management.inventory.domain.InventoryTransaction;
import com.example.construction_management.exception.BusinessException;
import com.example.construction_management.exception.ErrorCode;
import com.example.construction_management.inventory.domain.TransactionType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Phiếu nhập. Không gắn được với đơn vì chưa có luồng khách trả hàng. */
@Component
@RequiredArgsConstructor
class ReceiptPosting implements SlipPosting {

    private final StockLedger ledger;

    @Override
    public boolean handles(InventoryTransaction slip) {
        return slip.getType() == TransactionType.IN;
    }

    @Override
    public void check(InventoryTransaction slip) {
        if (slip.getOrder() != null) {
            throw new BusinessException(ErrorCode.RECEIPT_CANNOT_HAVE_ORDER);
        }
    }

    @Override
    public void post(InventoryTransaction slip) {
        ledger.receive(StockSlip.of(slip));
    }
}
