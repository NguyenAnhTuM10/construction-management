package com.example.construction_management.inventory.application;

import com.example.construction_management.exception.BusinessException;
import com.example.construction_management.exception.ErrorCode;
import com.example.construction_management.inventory.domain.TransactionReason;
import com.example.construction_management.inventory.domain.InventoryTransaction;
import com.example.construction_management.inventory.domain.InventoryTransactionItem;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Phần của phiếu kho mà sổ tồn cần: mỗi sản phẩm một dòng, xếp theo productId tăng dần. */
public record StockSlip(long transactionId, long warehouseId, List<Line> lines) {

    /** {@code value} là tổng tiền của các dòng cùng sản phẩm, dùng để tính giá vốn bình quân. */
    public record Line(long productId, long quantity, BigDecimal value) {
    }

    public static StockSlip of(InventoryTransaction slip) {
        return new StockSlip(slip.getId(), slip.getWarehouse().getId(), linesOf(slip));
    }

    /** Phiếu gắn đơn luôn là phiếu bán, để trả hàng hay điều chỉnh không lỡ làm đơn thành đã xuất. */
    static void requireSale(InventoryTransaction slip) {
        if (slip.getReason() != TransactionReason.SALE) {
            throw new BusinessException(ErrorCode.ORDER_SLIP_MUST_BE_SALE);
        }
    }

    /** Cộng các dòng trùng sản phẩm. Dùng được cho phiếu chưa lưu, lúc kiểm trước khi cấp mã. */
    static List<Line> linesOf(InventoryTransaction slip) {
        Map<Long, Line> lines = new TreeMap<>();
        for (InventoryTransactionItem item : slip.getItems()) {
            long productId = item.getProduct().getId();
            BigDecimal value = item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
            lines.merge(productId, new Line(productId, item.getQuantity(), value),
                    (a, b) -> new Line(productId, a.quantity() + b.quantity(), a.value().add(b.value())));
        }
        return List.copyOf(lines.values());
    }
}
