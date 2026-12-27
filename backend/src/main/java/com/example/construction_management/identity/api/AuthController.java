package com.example.construction_management.identity.api;

import com.example.construction_management.dto.ApiResponse;
import com.example.construction_management.identity.application.AuthenticationService;
import com.example.construction_management.identity.application.ProfileService;
import com.example.construction_management.identity.application.UserAccountService;
import com.example.construction_management.identity.application.dto.LoginRequest;
import com.example.construction_management.identity.application.dto.LoginResponse;
import com.example.construction_management.identity.application.dto.LogoutRequest;
import com.example.construction_management.identity.application.dto.RefreshTokenRequest;
import com.example.construction_management.identity.application.dto.RegisterRequest;
import com.example.construction_management.identity.application.dto.RegisterResponse;
import com.example.construction_management.identity.application.dto.UserResponse;
import com.example.construction_management.shared.security.AllowedRoles;
import com.example.construction_management.shared.security.AnyAuthenticated;
import com.example.construction_management.shared.security.PublicEndpoint;
import com.example.construction_management.shared.security.RoleName;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/auth")
@Tag(name = "Authentication", description = "Endpoints for user login, token refresh and user info")
public class AuthController {

    private final AuthenticationService authenticationService;
    private final ProfileService profileService;
    private final UserAccountService accountService;

    @PublicEndpoint
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@RequestBody LoginRequest request) {
        return ResponseEntity.ok(ApiResponse.success(authenticationService.login(request), "Login Successfully"));
    }

    @PublicEndpoint
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<LoginResponse>> refreshToken(@RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(ApiResponse.success(authenticationService.refresh(request), "Token refreshed"));
    }

    @PublicEndpoint
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(@RequestBody(required = false) LogoutRequest request) {
        authenticationService.logout(request == null ? null : request.getRefreshToken());
        return ResponseEntity.ok(ApiResponse.success(null, "Logged out successfully"));
    }

    @AnyAuthenticated
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> getCurrentUser() {
        return ResponseEntity.ok(ApiResponse.success(profileService.currentProfile(), "User info retrieved"));
    }

    @AllowedRoles(RoleName.ADMIN)
    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.ok(accountService.register(request));
    }
}
