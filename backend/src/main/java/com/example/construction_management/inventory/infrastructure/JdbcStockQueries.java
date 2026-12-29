package com.example.construction_management.inventory.infrastructure;

import com.example.construction_management.inventory.application.StockQueries;
import com.example.construction_management.inventory.application.dto.OrderToIssue;
import com.example.construction_management.inventory.application.dto.StockMismatch;
import com.example.construction_management.inventory.application.dto.StockReconciliation;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Mỗi câu hỏi dùng số truy vấn cố định, không phụ thuộc số đơn. */
@Repository
@RequiredArgsConstructor
@Transactional(readOnly = true)
class JdbcStockQueries implements StockQueries {

    private final JdbcClient jdbc;

    @Override
    public List<OrderToIssue> ordersToIssue() {
        throw new UnsupportedOperationException("1c");
    }

    @Override
    public StockReconciliation reconciliation() {
        throw new UnsupportedOperationException("1c");
    }

    @Override
    public List<StockMismatch> mismatches() {
        throw new UnsupportedOperationException("1c");
    }
}
