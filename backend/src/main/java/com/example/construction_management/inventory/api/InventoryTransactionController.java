
package com.example.construction_management.inventory.api;

import com.example.construction_management.inventory.application.dto.LinkOrderRequest;
import com.example.construction_management.inventory.application.OrderReconciler;
import com.example.construction_management.shared.security.AllowedRoles;
import com.example.construction_management.shared.security.RoleName;
import com.example.construction_management.dto.ApiResponse;
import com.example.construction_management.inventory.application.dto.InventoryTransactionRequest;
import com.example.construction_management.inventory.application.dto.InventoryTransactionResponse;
import com.example.construction_management.inventory.application.dto.InventoryTransactionSummaryResponse;
import com.example.construction_management.inventory.application.InventoryTransactionService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@AllowedRoles({RoleName.ADMIN, RoleName.WAREHOUSE})
@RequestMapping("/inventory/transactions")
@RequiredArgsConstructor
@Tag(name = "Inventory Transaction", description = "Endpoints for managing inventory transactions")
public class InventoryTransactionController {
    private final InventoryTransactionService transactionService;
    private final OrderReconciler reconciler;

    @GetMapping
    public ResponseEntity<ApiResponse<List<InventoryTransactionSummaryResponse>>> getAllTransactions() {
        return ResponseEntity.ok(ApiResponse.success(transactionService.getAllTransactions()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<InventoryTransactionResponse>> getTransactionById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(transactionService.getTransactionById(id)));
    }

    @GetMapping("/warehouse/{warehouseId}")
    public ResponseEntity<ApiResponse<List<InventoryTransactionSummaryResponse>>> getTransactionsByWarehouse(
            @PathVariable Long warehouseId) {
        return ResponseEntity.ok(ApiResponse.success(
                transactionService.getTransactionsByWarehouse(warehouseId)));
    }

    @GetMapping("/type/{type}")
    public ResponseEntity<ApiResponse<List<InventoryTransactionSummaryResponse>>> getTransactionsByType(
            @PathVariable String type) {
        return ResponseEntity.ok(ApiResponse.success(transactionService.getTransactionsByType(type)));
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<ApiResponse<List<InventoryTransactionSummaryResponse>>> getTransactionsByStatus(
            @PathVariable String status) {
        return ResponseEntity.ok(ApiResponse.success(transactionService.getTransactionsByStatus(status)));
    }

    @GetMapping("/date-range")
    public ResponseEntity<ApiResponse<List<InventoryTransactionSummaryResponse>>> getTransactionsByDateRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end) {
        return ResponseEntity.ok(ApiResponse.success(
                transactionService.getTransactionsByDateRange(start, end)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<InventoryTransactionResponse>> createTransaction(
            @Valid @RequestBody InventoryTransactionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(transactionService.createTransaction(request)));
    }

    @PostMapping("/{id}/complete")
    public ResponseEntity<ApiResponse<InventoryTransactionResponse>> completeTransaction(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(transactionService.completeTransaction(id)));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<InventoryTransactionResponse>> cancelTransaction(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(transactionService.cancelTransaction(id)));
    }

    /** Gắn phiếu xuất bán của bản cũ vào đơn mà nó đã xuất hàng cho. */
    @AllowedRoles(RoleName.ADMIN)
    @PostMapping("/{id}/link-order")
    public ResponseEntity<ApiResponse<InventoryTransactionResponse>> linkOrder(
            @PathVariable Long id, @Valid @RequestBody LinkOrderRequest request) {
        return ResponseEntity.ok(ApiResponse.success(reconciler.linkSlip(id, request.orderId())));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteTransaction(@PathVariable Long id) {
        transactionService.deleteTransaction(id);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}