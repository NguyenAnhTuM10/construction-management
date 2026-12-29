package com.example.construction_management.inventory.application;

import com.example.construction_management.entity.Order;
import com.example.construction_management.enums.OrderStatus;
import com.example.construction_management.enums.StockStatus;
import com.example.construction_management.exception.BusinessException;
import com.example.construction_management.exception.ErrorCode;
import com.example.construction_management.inventory.application.dto.InventoryTransactionResponse;
import com.example.construction_management.inventory.domain.InventoryTransaction;
import com.example.construction_management.inventory.domain.InventoryTransactionRepository;
import com.example.construction_management.inventory.domain.TransactionReason;
import com.example.construction_management.inventory.domain.TransactionStatus;
import com.example.construction_management.inventory.domain.TransactionType;
import com.example.construction_management.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Khớp lại đơn và phiếu của bản cũ. Bản cũ không lưu phiếu xuất bán cho đơn nào, nên hàng đã rời kho mà đơn vẫn bị
 * coi là chưa xuất. Không thao tác nào ở đây đổi số trong kho.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OrderReconciler {

    private final OrderRepository orders;
    private final InventoryTransactionRepository slips;
    private final InventoryTransactionMapper slipMapper;
    private final UnissuedQuantities unissued;
    private final StockLedger ledger;

    /** Gắn phiếu xuất bán cũ vào đơn mà nó đã xuất hàng cho. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InventoryTransactionResponse linkSlip(Long slipId, Long orderId) {
        Order order = lockOrder(orderId);
        InventoryTransaction slip = slips.findByIdForUpdate(slipId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TRANSACTION_NOT_FOUND));
        if (!isUnlinkedSale(slip) || order.getStatus() == OrderStatus.CANCELLED) {
            throw new BusinessException(ErrorCode.SLIP_CANNOT_BE_LINKED);
        }
        unissued.requireCovering(order, slip);

        if (order.getStockStatus() == StockStatus.RESERVED) {
            ledger.releaseIssuedEarlier(StockSlip.of(slip), orderId);
        }
        if (unissued.after(order, slip).isEmpty()) {
            order.setStockStatus(StockStatus.ISSUED);
        }
        slip.setOrder(order);

        log.info("Gắn phiếu {} vào đơn {}", slip.getTransactionCode(), orderId);
        return slipMapper.toResponse(slip);
    }

    /** Kho đã được kiểm kê lại nên đơn đã giao này không cần phiếu bù nữa. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void settleDeliveredOrder(Long orderId) {
        Order order = lockOrder(orderId);
        if (!order.isDeliveredWithoutSlip()) {
            throw new BusinessException(ErrorCode.ORDER_NOT_AWAITING_SLIP);
        }
        order.setStockStatus(StockStatus.ISSUED);
        log.info("Đơn {} được đánh dấu đã kiểm kê, không cần phiếu bù", orderId);
    }

    private static boolean isUnlinkedSale(InventoryTransaction slip) {
        return slip.getOrder() == null
                && slip.getType() == TransactionType.OUT
                && slip.getReason() == TransactionReason.SALE
                && slip.getStatus() == TransactionStatus.COMPLETED;
    }

    private Order lockOrder(Long orderId) {
        return orders.findByIdForUpdate(orderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
    }
}
