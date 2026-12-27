package com.example.construction_management.identity.application;

import com.example.construction_management.exception.BusinessException;
import com.example.construction_management.exception.ErrorCode;
import com.example.construction_management.identity.application.dto.LoginRequest;
import com.example.construction_management.identity.application.dto.LoginResponse;
import com.example.construction_management.identity.application.dto.RefreshTokenRequest;
import com.example.construction_management.identity.domain.User;
import com.example.construction_management.identity.domain.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Đăng nhập, làm mới token, đăng xuất. */
@Service
@RequiredArgsConstructor
public class AuthenticationService {

    private final AuthenticationManager authenticationManager;
    private final TokenService tokenService;
    private final UserRepository userRepository;
    private final RefreshTokenStore refreshTokens;

    @Transactional
    public LoginResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));
        User user = userRepository.findByUsername(authentication.getName()).orElseThrow(this::unauthenticated);
        requireUnchangedSinceCheck(user);
        return openSession(user);
    }

    /**
     * Kiểm mật khẩu mất một lúc; nếu trong lúc đó ADMIN khóa hoặc đặt lại mật khẩu thì không mở phiên nữa.
     * Khóa dòng tài khoản trước dòng refresh token, cùng thứ tự với đặt lại mật khẩu, để hai bên không chờ chéo nhau.
     */
    private void requireUnchangedSinceCheck(User user) {
        userRepository.lockUsableAccountAndReadPassword(user.getId())
                .filter(current -> current.equals(user.getPassword()))
                .orElseThrow(this::unauthenticated);
    }

    /** Đổi refresh token lấy cặp mới; token cũ hết dùng vì mã băm của nó bị ghi đè. */
    @Transactional
    public LoginResponse refresh(RefreshTokenRequest request) {
        String token = request.getRefreshToken();
        if (tokenService.readRefreshToken(token).isEmpty()) {
            throw unauthenticated();
        }
        User user = refreshTokens.lockOwner(token)
                .filter(owner -> !owner.isLockedOut())
                .orElseThrow(this::unauthenticated);
        return openSession(user);
    }

    @Transactional
    public void logout(String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            refreshTokens.revoke(refreshToken);
        }
    }

    private LoginResponse openSession(User user) {
        String refreshToken = tokenService.issueRefreshToken(user.getId());
        refreshTokens.save(user, refreshToken);
        return LoginResponse.builder()
                .accessToken(tokenService.issueAccessToken(user.getId()))
                .refreshToken(refreshToken)
                .username(user.getUsername())
                .role(user.getRole() != null ? user.getRole().getName() : "UNKNOWN")
                .build();
    }

    private BusinessException unauthenticated() {
        return new BusinessException(ErrorCode.USER_UNAUTHENTICATED);
    }
}
