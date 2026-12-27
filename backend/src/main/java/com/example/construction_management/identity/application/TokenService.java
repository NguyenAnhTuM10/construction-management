package com.example.construction_management.identity.application;

import java.time.Duration;
import java.util.Optional;

/**
 * Cổng phát và đọc token. Lớp application không biết token được làm bằng thư viện nào.
 * Token mang mã tài khoản, không mang tên đăng nhập: xóa tài khoản rồi tạo lại cùng tên thì token cũ không dùng được.
 */
public interface TokenService {

    String issueAccessToken(Long accountId);

    String issueRefreshToken(Long accountId);

    /** Refresh token sống bao lâu, để lưu hạn cùng mã băm trong database. */
    Duration refreshTokenLifetime();

    /** Mã tài khoản, nếu đây là access token còn hạn và đúng chữ ký. Refresh token cho kết quả rỗng. */
    Optional<Long> readAccessToken(String token);

    /** Mã tài khoản, nếu đây là refresh token còn hạn và đúng chữ ký. Access token cho kết quả rỗng. */
    Optional<Long> readRefreshToken(String token);
}
