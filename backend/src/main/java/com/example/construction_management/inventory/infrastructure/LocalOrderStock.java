package com.example.construction_management.inventory.infrastructure;

import com.example.construction_management.dto.response.StockShortage;
import com.example.construction_management.entity.Order;
import com.example.construction_management.entity.OrderItem;
import com.example.construction_management.entity.Product;
import com.example.construction_management.enums.StockStatus;
import com.example.construction_management.inventory.application.StockLedger;
import com.example.construction_management.inventory.application.StockLine;
import com.example.construction_management.inventory.domain.InventoryTransactionRepository;
import com.example.construction_management.inventory.domain.TransactionStatus;
import com.example.construction_management.inventory.domain.TransactionType;
import com.example.construction_management.service.OrderStock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Adapter: đổi lời gọi của phần đơn hàng thành lời gọi sổ tồn trong cùng ứng dụng, rồi ghi kết quả lên đơn. */
@Component
@RequiredArgsConstructor
class LocalOrderStock implements OrderStock {

    private final StockLedger ledger;
    private final InventoryTransactionRepository slips;

    @Override
    public void reserve(Order order) {
        ledger.reserve(order.getId(), order.nextReservation(), linesOf(order));
        order.setStockStatus(StockStatus.RESERVED);
    }

    @Override
    public void replace(Order order) {
        Set<Long> products = new HashSet<>(ledger.held(order.getId()).keySet());
        linesOf(order).forEach(line -> products.add(line.productId()));
        ledger.lock(products);
        ledger.release(order.getId(), order.getReservationVersion());
        reserve(order);
    }

    @Override
    public void release(Order order) {
        ledger.release(order.getId(), order.getReservationVersion());
        order.setStockStatus(StockStatus.RELEASED);
    }

    @Override
    public boolean hasIssued(Order order) {
        return slips.existsByOrderIdAndTypeAndStatus(order.getId(), TransactionType.OUT, TransactionStatus.COMPLETED);
    }

    @Override
    public List<StockShortage> shortagesOf(Order order) {
        Map<Long, Product> products = order.getItems().stream()
                .collect(Collectors.toMap(item -> item.getProduct().getId(), OrderItem::getProduct, (a, b) -> a));
        List<StockShortage> shortages = new ArrayList<>();
        for (StockLine line : linesOf(order)) {
            Product product = products.get(line.productId());
            if (line.quantity() > product.getStock()) {
                shortages.add(new StockShortage(product.getId(), product.getCode(), product.getName(),
                        line.quantity(), product.getStock()));
            }
        }
        return shortages;
    }

    /** Mỗi sản phẩm một dòng, cộng bằng long, xếp theo productId. Dòng số lượng không dương của dữ liệu cũ bị bỏ qua. */
    private static List<StockLine> linesOf(Order order) {
        Map<Long, Long> quantities = order.getItems().stream()
                .filter(item -> item.getQuantity() > 0)
                .collect(Collectors.groupingBy(item -> item.getProduct().getId(), TreeMap::new,
                        Collectors.summingLong(OrderItem::getQuantity)));
        return quantities.entrySet().stream()
                .map(entry -> new StockLine(entry.getKey(), entry.getValue()))
                .toList();
    }
}
