package com.example.construction_management.enums;

/**
 * Trạng thái hàng của đơn. Để trống là đơn cũ đã giao mà không đủ phiếu xuất.
 * Giai đoạn tách kho thêm WAITING (chờ kho trả lời).
 */
public enum StockStatus {
    /** Đã giữ đủ, có thể đã xuất một phần */
    RESERVED,
    /** Không đủ hàng để giữ; chỉ có ở đơn của bản cũ */
    REJECTED,
    /** Đã xuất đủ khỏi kho */
    ISSUED,
    /** Đã bỏ giữ vì hủy đơn */
    RELEASED
}
