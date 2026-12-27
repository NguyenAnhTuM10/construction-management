package com.example.construction_management.identity.application;

import java.time.Duration;
import java.util.Optional;

/** Cổng phát và đọc token. Lớp application không biết token được làm bằng thư viện nào. */
public interface TokenService {

    String issueAccessToken(String username);

    String issueRefreshToken(String username);

    /** Refresh token sống bao lâu, để lưu hạn cùng mã băm trong database. */
    Duration refreshTokenLifetime();

    /** Tên đăng nhập, nếu đây là access token còn hạn và đúng chữ ký. Refresh token cho kết quả rỗng. */
    Optional<String> readAccessToken(String token);

    /** Tên đăng nhập, nếu đây là refresh token còn hạn và đúng chữ ký. Access token cho kết quả rỗng. */
    Optional<String> readRefreshToken(String token);
}
