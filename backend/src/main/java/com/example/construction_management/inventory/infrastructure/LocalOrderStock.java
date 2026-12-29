package com.example.construction_management.inventory.infrastructure;

import com.example.construction_management.dto.response.StockShortage;
import com.example.construction_management.entity.Order;
import com.example.construction_management.inventory.application.StockLedger;
import com.example.construction_management.service.OrderStock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/** Adapter: đổi lời gọi của phần đơn hàng thành lời gọi sổ tồn trong cùng ứng dụng, rồi ghi kết quả lên đơn. */
@Component
@RequiredArgsConstructor
class LocalOrderStock implements OrderStock {

    private final StockLedger ledger;

    @Override
    public void reserve(Order order) {
        throw new UnsupportedOperationException("1c");
    }

    @Override
    public void replace(Order order) {
        throw new UnsupportedOperationException("1c");
    }

    @Override
    public void release(Order order) {
        throw new UnsupportedOperationException("1c");
    }

    @Override
    public boolean hasIssued(Order order) {
        throw new UnsupportedOperationException("1c");
    }

    @Override
    public List<StockShortage> shortagesOf(Order order) {
        throw new UnsupportedOperationException("1c");
    }
}
