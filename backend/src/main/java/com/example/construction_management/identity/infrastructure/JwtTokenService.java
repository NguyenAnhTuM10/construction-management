package com.example.construction_management.identity.infrastructure;

import com.example.construction_management.identity.application.TokenService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Optional;

/** Adapter: bọc thư viện jjwt sau cổng {@link TokenService}. */
@Component
public class JwtTokenService implements TokenService {

    private static final String TYPE_CLAIM = "type";
    private static final String ACCESS = "ACCESS";
    private static final String REFRESH = "REFRESH";

    private final JwtProperties properties;
    private final SecretKey key;
    private final SecureRandom random = new SecureRandom();

    public JwtTokenService(JwtProperties properties, JwtSecretPolicy secretPolicy) {
        secretPolicy.check(properties.secret());
        this.properties = properties;
        this.key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public String issueAccessToken(Long accountId) {
        return issue(accountId, ACCESS, properties.accessTokenTtl());
    }

    @Override
    public String issueRefreshToken(Long accountId) {
        return issue(accountId, REFRESH, properties.refreshTokenTtl());
    }

    @Override
    public Duration refreshTokenLifetime() {
        return properties.refreshTokenTtl();
    }

    @Override
    public Optional<Long> readAccessToken(String token) {
        return read(token, ACCESS);
    }

    @Override
    public Optional<Long> readRefreshToken(String token) {
        return read(token, REFRESH);
    }

    private String issue(Long accountId, String type, Duration lifetime) {
        Instant now = Instant.now();
        return Jwts.builder()
                // Mã ngẫu nhiên để hai token phát trong cùng một giây vẫn khác nhau
                .id(randomId())
                .subject(accountId.toString())
                .claim(TYPE_CLAIM, type)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(lifetime)))
                .signWith(key)
                .compact();
    }

    private Optional<Long> read(String token, String expectedType) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            return expectedType.equals(claims.get(TYPE_CLAIM))
                    ? Optional.of(Long.valueOf(claims.getSubject()))
                    : Optional.empty();
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private String randomId() {
        byte[] bytes = new byte[9];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
