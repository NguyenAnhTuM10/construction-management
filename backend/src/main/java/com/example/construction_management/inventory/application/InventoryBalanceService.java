package com.example.construction_management.inventory.application;

import com.example.construction_management.inventory.application.dto.InventoryBalanceResponse;
import com.example.construction_management.inventory.domain.InventoryBalance;
import com.example.construction_management.exception.BusinessException;
import com.example.construction_management.exception.ErrorCode;
import com.example.construction_management.inventory.domain.InventoryBalanceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/** Tồn theo từng kho, chỉ đọc. Muốn đổi số phải đi qua StockLedger. */
@Service
@RequiredArgsConstructor
public class InventoryBalanceService {
    private final InventoryBalanceRepository balanceRepository;
    private final InventoryBalanceMapper balanceMapper;

    public List<InventoryBalanceResponse> getAllBalances() {
        return balanceMapper.toResponseList(balanceRepository.findAll());
    }

    public List<InventoryBalanceResponse> getBalancesByWarehouse(Long warehouseId) {
        return balanceMapper.toResponseList(balanceRepository.findByWarehouseId(warehouseId));
    }

    public List<InventoryBalanceResponse> getBalancesByProduct(Long productId) {
        return balanceMapper.toResponseList(balanceRepository.findByProductId(productId));
    }

    public InventoryBalanceResponse getBalance(Long warehouseId, Long productId) {
        InventoryBalance balance = balanceRepository
                .findByWarehouseIdAndProductId(warehouseId, productId)
                .orElseThrow(() -> new BusinessException(ErrorCode.WAREHOUSE_NOT_EXISTED));
        return balanceMapper.toResponse(balance);
    }

    public List<InventoryBalanceResponse> getLowStockProducts(Integer threshold) {
        return balanceMapper.toResponseList(balanceRepository.findLowStockProducts(threshold));
    }

    /** Tổng số đang nằm trong mọi kho của một sản phẩm. */
    public Integer getTotalStockByProduct(Long productId) {
        return balanceRepository.sumQuantityByProductId(productId);
    }
}
