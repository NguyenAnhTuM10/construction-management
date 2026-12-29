package com.example.construction_management.service;

import com.example.construction_management.dto.response.StockShortage;
import com.example.construction_management.entity.Order;

import java.util.List;

/**
 * Những gì phần đơn hàng cần ở kho. Đơn hàng chỉ biết interface này, không biết bảng tồn.
 * Hiện kho nằm cùng ứng dụng nên bản cài đặt gọi thẳng; khi tách kho thì thay bằng bản gửi sự kiện.
 * Mọi hàm đều cần transaction đang mở, đơn đã có id và dòng đơn đã được khóa (trừ đơn vừa tạo).
 */
public interface OrderStock {

    /** Giữ đủ mọi món rồi đánh dấu đơn RESERVED. Thiếu một món thì ném InsufficientStockException, không giữ món nào. */
    void reserve(Order order);

    /** Bỏ lượt giữ cũ và giữ lại theo dòng hàng hiện tại của đơn, tính cả phần đơn đang giữ. */
    void replace(Order order);

    /** Bỏ mọi lượt giữ và đánh dấu đơn RELEASED. Đơn không giữ gì thì chỉ đánh dấu. */
    void release(Order order);

    /** Đơn đã có phiếu xuất hoàn thành, dù chưa đủ. */
    boolean hasIssued(Order order);

    /** Các món đang thiếu nếu giữ hàng ngay lúc này. Chỉ để hiển thị. */
    List<StockShortage> shortagesOf(Order order);
}
