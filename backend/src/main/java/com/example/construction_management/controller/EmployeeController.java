package com.example.construction_management.controller;

import com.example.construction_management.shared.security.AllowedRoles;
import com.example.construction_management.shared.security.RoleName;
import com.example.construction_management.dto.ApiResponse;
import com.example.construction_management.dto.request.EmployeeRequest;
import com.example.construction_management.dto.response.EmployeeBasicResponse;
import com.example.construction_management.dto.response.EmployeeResponse;
import com.example.construction_management.shared.security.CurrentUser;
import com.example.construction_management.service.EmployeeService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@AllowedRoles(RoleName.ADMIN)
@RequiredArgsConstructor
@RequestMapping("/employees")
@Tag(name = "Employee Management", description = "Endpoints for managing employee records ")
public class EmployeeController {

    private final EmployeeService employeeService;
    private final CurrentUser currentUser;

    // API cho dropdown "Liên kết nhân viên"
    @GetMapping("/without-account")
    public ResponseEntity<ApiResponse<List<EmployeeResponse>>> getEmployeesWithoutAccount() {
        List<EmployeeResponse> employees = employeeService.getEmployeesWithoutAccount();
        return ResponseEntity.ok(ApiResponse.success(employees, "Employees without account retrieved"));
    }
    // GET /employees
    @AllowedRoles({RoleName.ADMIN, RoleName.SALE, RoleName.ACCOUNTANT})
    @GetMapping
    public ResponseEntity<ApiResponse<List<?>>> getAllEmployees() {
        List<EmployeeResponse> full = employeeService.getAllEmployees();
        List<?> employees = seesFullRecord() ? full : full.stream().map(EmployeeBasicResponse::from).toList();
        return ResponseEntity.ok(ApiResponse.success(employees, "Employee list retrieved successfully"));
    }

    // GET /employees/{id}
    @AllowedRoles({RoleName.ADMIN, RoleName.SALE, RoleName.ACCOUNTANT})
    @GetMapping("/{employeeId}")
    public ResponseEntity<ApiResponse<Object>> getEmployeeById(@PathVariable Long employeeId) {
        EmployeeResponse full = employeeService.getEmployeeById(employeeId);
        Object employee = seesFullRecord() ? full : EmployeeBasicResponse.from(full);
        return ResponseEntity.ok(ApiResponse.success(employee, "Employee retrieved successfully"));
    }

    // POST /employees
    @PostMapping
    public ResponseEntity<ApiResponse<EmployeeResponse>> createEmployee(@Valid @RequestBody EmployeeRequest request) {
        EmployeeResponse newEmployee = employeeService.createEmployee(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success(newEmployee, "Employee created successfully"));
    }

    // PUT /employees/{id}
    @PutMapping("/{employeeId}")
    public ResponseEntity<ApiResponse<EmployeeResponse>> updateEmployee(
            @PathVariable Long employeeId,
            @Valid @RequestBody EmployeeRequest request) {

        EmployeeResponse updatedEmployee = employeeService.updateEmployee(employeeId, request);
        return ResponseEntity.ok(ApiResponse.success(updatedEmployee, "Employee updated successfully"));
    }

    // DELETE /employees/{id}
    @DeleteMapping("/{employeeId}")
    public ResponseEntity<ApiResponse<Void>> deleteEmployee(@PathVariable Long employeeId) {
        employeeService.deleteEmployee(employeeId);
        return ResponseEntity.ok(ApiResponse.success(null, "Employee deleted successfully"));
    }

    /** Mặc định là bản rút gọn: vai trò mới không tự thấy lương và giấy tờ tùy thân. */
    private boolean seesFullRecord() {
        return currentUser.hasAnyRole(RoleName.ADMIN, RoleName.ACCOUNTANT);
    }
}
