package com.example.construction_management.identity.api;

import com.example.construction_management.dto.ApiResponse;
import com.example.construction_management.identity.application.ProfileService;
import com.example.construction_management.identity.application.dto.ChangePasswordRequest;
import com.example.construction_management.identity.application.dto.UpdatePersonalDataRequest;
import com.example.construction_management.identity.application.dto.UserResponse;
import com.example.construction_management.shared.security.AnyAuthenticated;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/user")
@AnyAuthenticated
@Tag(name = "User Self-Service", description = "Endpoints for user to manage their own profile and password")
public class ProfileController {

    private final ProfileService profileService;

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> getMyInfo() {
        return ResponseEntity.ok(ApiResponse.success(
                profileService.currentProfile(), "Personal info retrieved successfully"));
    }

    @PutMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> updateMyInfo(
            @Valid @RequestBody UpdatePersonalDataRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                profileService.updatePersonalData(request), "Personal info updated successfully"));
    }

    @PostMapping("/me/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        profileService.changePassword(request);
        return ResponseEntity.ok(ApiResponse.success("Password changed successfully"));
    }
}
