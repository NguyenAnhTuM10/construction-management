package com.example.construction_management.inventory.infrastructure;

import com.example.construction_management.inventory.application.StockLedger;
import com.example.construction_management.inventory.application.StockLine;
import com.example.construction_management.inventory.application.StockSlip;
import com.example.construction_management.shared.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Viết SQL trực tiếp thay vì qua entity: điều kiện còn đủ hàng phải nằm trong chính câu UPDATE để hai request
 * cùng lúc không thể cùng đọc một số tồn rồi cùng trừ.
 */
@Repository
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
class JdbcStockLedger implements StockLedger {

    private final JdbcClient jdbc;
    private final CurrentUser currentUser;

    @Override
    public void open(long productId) {
        throw new UnsupportedOperationException("1c");
    }

    @Override
    public void close(long productId) {
        throw new UnsupportedOperationException("1c");
    }

    @Override
    public void lock(Collection<Long> productIds) {
        throw new UnsupportedOperationException("1c");
    }

    @Override
    public void reserve(long orderId, int version, List<StockLine> lines) {
        throw new UnsupportedOperationException("1c");
    }

    @Override
    public void release(long orderId, int version) {
        throw new UnsupportedOperationException("1c");
    }

    @Override
    public void receive(StockSlip slip) {
        throw new UnsupportedOperationException("1c");
    }

    @Override
    public void issueReserved(StockSlip slip, long orderId) {
        throw new UnsupportedOperationException("1c");
    }

    @Override
    public void issueUnreserved(StockSlip slip, Long orderId) {
        throw new UnsupportedOperationException("1c");
    }

    @Override
    public Map<Long, Integer> held(long orderId) {
        throw new UnsupportedOperationException("1c");
    }
}
