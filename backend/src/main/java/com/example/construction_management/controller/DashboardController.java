package com.example.construction_management.controller;


import com.example.construction_management.shared.security.AllowedRoles;
import com.example.construction_management.shared.security.RoleName;
import com.example.construction_management.dto.ApiResponse;
import com.example.construction_management.dto.response.DashboardSummaryResponse;

import com.example.construction_management.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@AllowedRoles(RoleName.ADMIN)
@RequestMapping("/dashboard")
@RequiredArgsConstructor
@Tag(name = "Dashboard", description = "Dashboard overview and statistics")
public class DashboardController {
    private final DashboardService dashboardService;

    @GetMapping("/summary")
    @Operation(summary = "Get dashboard summary (Admin only)")
    public ResponseEntity<ApiResponse<DashboardSummaryResponse>> getDashboardSummary() {
        return ResponseEntity.ok(ApiResponse.success(dashboardService.getDashboardSummary()));
    }
}