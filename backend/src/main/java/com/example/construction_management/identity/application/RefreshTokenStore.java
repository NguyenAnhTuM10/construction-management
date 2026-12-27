package com.example.construction_management.identity.application;

import com.example.construction_management.identity.domain.RefreshToken;
import com.example.construction_management.identity.domain.RefreshTokenRepository;
import com.example.construction_management.identity.domain.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Lưu refresh token, mỗi người một dòng. Database chỉ giữ mã băm: cột dài 255 và lộ database cũng không dùng được.
 * Các hàm phải được gọi trong một transaction.
 */
@Component
@RequiredArgsConstructor
class RefreshTokenStore {

    private final RefreshTokenRepository repository;
    private final TokenService tokenService;

    void save(User user, String token) {
        RefreshToken entry = repository.findByUser(user)
                .orElseGet(() -> RefreshToken.builder().user(user).build());
        entry.setToken(hash(token));
        entry.setExpiryDate(Instant.now().plus(tokenService.refreshTokenLifetime()));
        entry.setRevoked(false);
        repository.save(entry);
    }

    /** Chủ của token còn dùng được; dòng của token bị khóa tới hết transaction. */
    Optional<User> lockOwner(String token) {
        return repository.lockByToken(hash(token))
                .filter(entry -> !entry.isRevoked() && entry.getExpiryDate().isAfter(Instant.now()))
                .map(RefreshToken::getUser);
    }

    void revoke(String token) {
        repository.revokeByToken(hash(token));
    }

    /**
     * Ghi thay đổi của tài khoản xuống trước rồi mới đụng bảng refresh token, cùng thứ tự với đăng nhập.
     * Nếu để Hibernate tự chọn thì nó ghi tài khoản sau cùng, và hai bên có thể chờ chéo nhau.
     */
    void revokeAllOf(User user) {
        repository.flush();
        repository.revokeByUser(user);
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
