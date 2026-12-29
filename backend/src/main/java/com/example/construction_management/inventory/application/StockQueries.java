package com.example.construction_management.inventory.application;

import com.example.construction_management.inventory.application.dto.OrderToIssue;
import com.example.construction_management.inventory.application.dto.StockMismatch;
import com.example.construction_management.inventory.application.dto.StockReconciliation;

import java.util.List;

/** Các câu hỏi chỉ đọc về tồn kho và đơn hàng. */
public interface StockQueries {

    /** Đơn PROCESSING chưa xuất đủ, đơn cũ trước. */
    List<OrderToIssue> ordersToIssue();

    StockReconciliation reconciliation();

    List<StockMismatch> mismatches();
}
