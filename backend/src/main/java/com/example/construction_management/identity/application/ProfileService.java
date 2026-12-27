package com.example.construction_management.identity.application;

import com.example.construction_management.exception.BusinessException;
import com.example.construction_management.exception.ErrorCode;
import com.example.construction_management.identity.application.dto.ChangePasswordRequest;
import com.example.construction_management.identity.application.dto.UpdatePersonalDataRequest;
import com.example.construction_management.identity.application.dto.UserResponse;
import com.example.construction_management.identity.domain.User;
import com.example.construction_management.identity.domain.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Hồ sơ và mật khẩu của chính người đang gọi. */
@Service
@RequiredArgsConstructor
public class ProfileService {

    private final CurrentAccountService currentAccount;
    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenStore refreshTokens;

    @Transactional(readOnly = true)
    public UserResponse currentProfile() {
        return userMapper.toUserResponse(currentAccount.require());
    }

    /** Chỉ email sửa được; vai trò, nhân viên và trạng thái khóa do ADMIN quản lý. */
    @Transactional
    public UserResponse updatePersonalData(UpdatePersonalDataRequest request) {
        User user = currentAccount.require();
        String email = request.getEmail();
        if (email != null && !email.isBlank() && !email.equalsIgnoreCase(user.getEmail())) {
            if (userRepository.existsByEmail(email)) {
                throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
            }
            user.setEmail(email);
        }
        return userMapper.toUserResponse(user);
    }

    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        User user = currentAccount.require();
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BusinessException(ErrorCode.WRONG_PASSWORD);
        }
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BusinessException(ErrorCode.NOT_MATHES_PASSWORD);
        }
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        refreshTokens.revokeAllOf(user);
    }
}
