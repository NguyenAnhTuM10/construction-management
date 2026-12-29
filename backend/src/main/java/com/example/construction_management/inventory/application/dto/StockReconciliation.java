package com.example.construction_management.inventory.application.dto;

import com.example.construction_management.dto.response.StockShortage;
import com.example.construction_management.enums.OrderStatus;

import java.time.LocalDateTime;
import java.util.List;

/** Những chỗ kho và đơn chưa khớp, để người quản lý quyết định. Ứng dụng không tự sửa số. */
public record StockReconciliation(List<ShortOrder> ordersShortOfStock, List<OrderToIssue> deliveredWithoutSlip,
                                  List<StaleReservation> staleReservations, List<UnlinkedSlip> unlinkedSaleSlips) {

    /** Đơn của bản cũ không đủ hàng để giữ. */
    public record ShortOrder(Long orderId, String customerName, OrderStatus status, LocalDateTime createdDate,
                             List<StockShortage> shortages) {
    }

    /** Đơn chờ xác nhận đã giữ hàng quá 7 ngày. */
    public record StaleReservation(Long orderId, String customerName, LocalDateTime createdDate, long heldDays) {
    }

    /** Phiếu xuất bán của bản cũ, đã trừ kho nhưng không biết của đơn nào. */
    public record UnlinkedSlip(Long transactionId, String transactionCode, String warehouseName,
                               LocalDateTime transactionDate, List<SlipItem> items) {
    }

    public record SlipItem(Long productId, String productCode, String productName, String unit, long quantity) {
    }
}
