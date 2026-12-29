package com.example.construction_management.inventory.api;

import com.example.construction_management.shared.security.AllowedRoles;
import com.example.construction_management.shared.security.RoleName;
import com.example.construction_management.dto.ApiResponse;
import com.example.construction_management.inventory.application.InventoryBalanceService;
import com.example.construction_management.inventory.application.StockQueries;
import com.example.construction_management.inventory.application.dto.StockMismatch;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@AllowedRoles({RoleName.ADMIN, RoleName.WAREHOUSE})
@RequestMapping("/inventory/sync")
@RequiredArgsConstructor
@Tag(name = "Inventory Sync", description = "Kiểm tra số tồn giữa các nguồn")
public class InventorySyncController {

    private final InventoryBalanceService balanceService;
    private final StockQueries stockQueries;

    /**
     * Kiểm tra bảng tồn, tồn từng kho, lượt giữ và sổ biến động có khớp nhau không
     */
    @GetMapping("/check")
    @Operation(summary = "Kiểm tra chênh lệch tồn kho",
            description = "Liệt kê sản phẩm có số tồn không khớp giữa các nguồn; bình thường danh sách rỗng")
    public ResponseEntity<ApiResponse<List<StockMismatch>>> checkDiscrepancies() {
        return ResponseEntity.ok(ApiResponse.success(stockQueries.mismatches()));
    }

    /**
     * Lấy tổng tồn kho của một sản phẩm từ tất cả các kho
     */
    @GetMapping("/product/{productId}/total")
    @Operation(summary = "Lấy tổng tồn kho của sản phẩm",
            description = "Tính tổng số lượng tồn kho của sản phẩm từ tất cả các kho")
    @AllowedRoles({RoleName.ADMIN, RoleName.SALE, RoleName.ACCOUNTANT, RoleName.WAREHOUSE})
    public ResponseEntity<ApiResponse<ProductStockInfo>> getTotalStock(@PathVariable Long productId) {
        Integer totalStock = balanceService.getTotalStockByProduct(productId);
        return ResponseEntity.ok(ApiResponse.success(
                new ProductStockInfo(productId, totalStock)));
    }

    /**
     * Record để trả về thông tin tồn kho
     */
    public record ProductStockInfo(Long productId, Integer totalStock) {}
}