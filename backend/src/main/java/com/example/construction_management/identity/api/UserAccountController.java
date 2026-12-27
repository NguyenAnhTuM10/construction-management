package com.example.construction_management.identity.api;

import com.example.construction_management.dto.ApiResponse;
import com.example.construction_management.identity.application.dto.ResetPasswordRequest;
import com.example.construction_management.identity.application.dto.UpdateUserEmployeeRequest;
import com.example.construction_management.identity.application.dto.UpdateUserLockRequest;
import com.example.construction_management.identity.application.dto.UpdateUserRoleRequest;
import com.example.construction_management.identity.application.dto.UserResponse;
import com.example.construction_management.identity.application.UserAccountService;
import com.example.construction_management.shared.security.AllowedRoles;
import com.example.construction_management.shared.security.RoleName;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@Tag(name = "Admin Management", description = "Endpoints for admin to manage users")
@AllowedRoles(RoleName.ADMIN)
public class UserAccountController {

    private final UserAccountService accountService;

    /**
     * Lấy danh sách tất cả users
     */
    @GetMapping("/users")
    @Operation(summary = "Get all users", description = "Get list of all users in the system")
    public ResponseEntity<List<UserResponse>> getAllUsers() {
        List<UserResponse> response = accountService.getUsers();
        return ResponseEntity.ok(response);
    }

    /**
     * Lấy thông tin user theo ID
     */
    @GetMapping("/users/{id}")
    @Operation(summary = "Get user by ID", description = "Get user details by user ID")
    public ResponseEntity<ApiResponse<UserResponse>> getUserById(@PathVariable Long id) {
        UserResponse response = accountService.getUserById(id);
        return ResponseEntity.ok(ApiResponse.success(response, "User retrieved successfully"));
    }

    /**
     * Cập nhật role của user
     */
    @PutMapping("/role")
    @Operation(summary = "Update user role", description = "Update role for a specific user")
    public ResponseEntity<UserResponse> updateUserRole(
            @Valid @RequestBody UpdateUserRoleRequest request
    ) {
        UserResponse response = accountService.updateUserRole(request);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/users/{id}/employee")
    @Operation(summary = "Link employee", description = "Link or unlink the employee of a user account")
    public ResponseEntity<ApiResponse<UserResponse>> linkEmployee(
            @PathVariable Long id,
            @RequestBody UpdateUserEmployeeRequest request
    ) {
        UserResponse response = accountService.linkEmployee(id, request.getEmployeeId());
        return ResponseEntity.ok(ApiResponse.success(response, "Cập nhật nhân viên của tài khoản thành công"));
    }

    /**
     * Xóa user
     */
    @DeleteMapping("/users/{id}")
    @Operation(summary = "Delete user", description = "Delete a user by ID. Cannot delete ADMIN users.")
    public ResponseEntity<ApiResponse<Void>> deleteUser(@PathVariable Long id) {
        accountService.deleteUser(id);
        return ResponseEntity.ok(ApiResponse.success(null, "User deleted successfully"));
    }

    /**
     * Reset password cho user
     */
    @PostMapping("/users/{id}/reset-password")
    @Operation(summary = "Reset user password", description = "Reset password for a specific user")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @PathVariable Long id,
            @Valid @RequestBody ResetPasswordRequest request
    ) {
        accountService.resetPassword(id, request.getNewPassword());
        return ResponseEntity.ok(ApiResponse.success(null, "Password reset successfully"));
    }

    /**
     * Khóa/Mở khóa tài khoản user
     */
    @PatchMapping("/users/{id}/lock")
    @Operation(summary = "Lock/Unlock user", description = "Lock or unlock a user account")
    public ResponseEntity<ApiResponse<UserResponse>> toggleLock(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserLockRequest request
    ) {
        UserResponse response = accountService.toggleLock(id, request.getLocked());
        String message = request.getLocked() ? "User locked successfully" : "User unlocked successfully";
        return ResponseEntity.ok(ApiResponse.success(response, message));
    }
}
