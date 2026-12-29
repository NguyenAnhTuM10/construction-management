package com.example.construction_management.inventory.api;

import com.example.construction_management.dto.ApiResponse;
import com.example.construction_management.inventory.application.StockQueries;
import com.example.construction_management.inventory.application.dto.OrderToIssue;
import com.example.construction_management.inventory.application.dto.StockReconciliation;
import com.example.construction_management.shared.security.AllowedRoles;
import com.example.construction_management.shared.security.RoleName;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Việc của quầy kho: đơn chờ xuất và những chỗ kho chưa khớp với đơn. */
@RestController
@AllowedRoles({RoleName.ADMIN, RoleName.WAREHOUSE})
@RequestMapping("/inventory")
@RequiredArgsConstructor
public class StockDeskController {

    private final StockQueries stock;

    @GetMapping("/orders-to-issue")
    public ApiResponse<List<OrderToIssue>> ordersToIssue() {
        return ApiResponse.success(stock.ordersToIssue());
    }

    @GetMapping("/reconciliation")
    public ApiResponse<StockReconciliation> reconciliation() {
        return ApiResponse.success(stock.reconciliation());
    }
}
