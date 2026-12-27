package com.example.construction_management.identity.api;

import com.example.construction_management.dto.ApiResponse;
import com.example.construction_management.identity.application.dto.LoginRequest;
import com.example.construction_management.identity.application.dto.LogoutRequest;
import com.example.construction_management.identity.application.dto.RegisterRequest;
import com.example.construction_management.identity.application.dto.LoginResponse;
import com.example.construction_management.identity.application.dto.RefreshTokenRequest;
import com.example.construction_management.identity.application.dto.RegisterResponse;
import com.example.construction_management.identity.domain.User;
import com.example.construction_management.identity.application.AuthenticationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/auth")
@Slf4j
@Tag(name = "Authentication", description = "Endpoints for user login, token refresh and user info")
public class AuthController {

    // Loại bỏ các dependency không cần thiết cho Controller (AuthenticationManager, JwtTokenService, UserRepository)
    // Nếu logic liên quan đã được di chuyển vào AuthenticationService
    private final AuthenticationService  authService;

    // ✅ 1. Endpoint Login: Sạch sẽ (Lỗi được xử lý bởi GlobalExceptionHandler)
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@RequestBody LoginRequest loginRequest)
    {
        // Service ném BusinessException nếu login thất bại (VD: USER_NOT_FOUND, PASSWORD_INVALID)
        LoginResponse loginResponse = authService.login(loginRequest);

        // Trả về thành công
        return ResponseEntity.ok(ApiResponse.success(loginResponse, "Login Successfully"));
    }

    // ✅ 2. Endpoint Refresh Token: Sạch sẽ
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<LoginResponse>> refreshToken(
            @RequestBody RefreshTokenRequest request) {

        // Service ném BusinessException nếu token không hợp lệ hoặc user không tồn tại
        LoginResponse response = authService.refreshToken(request);

        // Trả về thành công
        return ResponseEntity.ok(ApiResponse.success(response, "Token refreshed"));
    }

    // ✅ 3. Endpoint Get Current User Info: Sạch sẽ
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<User>> getCurrentUser() {

        // Lấy Authentication object
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        // Service ném BusinessException nếu user không authenticated hoặc không tìm thấy
        User user = authService.getCurrentUser(authentication);

        // Trả về thành công
        return ResponseEntity.ok(ApiResponse.success(user, "User info retrieved"));
    }

    // ✅ 4. Endpoint Register User: Sạch sẽ
    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> register(
            @Valid @RequestBody RegisterRequest request) {  // ✅ Phải có @RequestBody

        // ✅ THÊM LOG ĐỂ DEBUG
        log.info("Controller received: {}", request);
        log.info("EmployeeId from controller: {}", request.getEmployeeId());

        RegisterResponse response = authService.register(request);
        return ResponseEntity.ok(response);
    }

    // ✅ 5. Endpoint Logout: Sạch sẽ
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(@RequestBody LogoutRequest request) {
        // Service xử lý việc vô hiệu hóa Refresh Token (nếu token không hợp lệ, sẽ ném BusinessException)
        String token  = request.getRefreshToken();
        authService.logout(token);

        // Trả về thành công
        return ResponseEntity.ok(ApiResponse.success(null, "Logged out successfully"));
    }
}