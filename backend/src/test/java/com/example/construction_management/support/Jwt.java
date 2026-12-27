package com.example.construction_management.support;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Sửa một token thật rồi ký lại, nên không phải đoán ứng dụng đặt claim gì. Cách đổi {@code app.jwt.secret} thành
 * khóa (UTF-8 hay base64) cũng không đoán: chọn cách nào kiểm được chữ ký của token thật.
 */
public final class Jwt {

    private final Map<String, Object> claims;
    private final SecretKey key;

    private Jwt(Map<String, Object> claims, SecretKey key) {
        this.claims = claims;
        this.key = key;
    }

    public static Jwt of(String realToken, String secret) {
        try {
            byte[] payload = Base64.getUrlDecoder().decode(realToken.split("\\.")[1]);
            Map<String, Object> claims = new ObjectMapper().readValue(payload, new TypeReference<>() {
            });
            return new Jwt(claims, keyThatVerifies(realToken, secret));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Cùng claim, ký đúng khóa, còn hạn: phải được chấp nhận. Dùng làm đối chứng. */
    public String resigned() {
        return sign(new Date(System.currentTimeMillis() + 600_000), key);
    }

    public String expired() {
        return sign(new Date(System.currentTimeMillis() - 60_000), key);
    }

    public String signedWithAnotherKey() {
        return sign(new Date(System.currentTimeMillis() + 600_000),
                Keys.hmacShaKeyFor("mot-khoa-khac-hoan-toan-du-dai-cho-HS512-0123456789-0123456789-abcdef"
                        .getBytes(StandardCharsets.UTF_8)));
    }

    public String unsigned() {
        Map<String, Object> copy = new LinkedHashMap<>(claims);
        copy.put("exp", System.currentTimeMillis() / 1000 + 600);
        return Jwts.builder().claims(copy).compact();
    }

    private String sign(Date expiration, SecretKey signingKey) {
        return Jwts.builder().claims(claims).expiration(expiration).signWith(signingKey).compact();
    }

    private static SecretKey keyThatVerifies(String token, String secret) {
        RuntimeException failure = null;
        for (boolean base64 : new boolean[]{false, true}) {
            try {
                SecretKey candidate = Keys.hmacShaKeyFor(base64
                        ? Decoders.BASE64.decode(secret) : secret.getBytes(StandardCharsets.UTF_8));
                Jwts.parser().verifyWith(candidate).build().parseSignedClaims(token);
                return candidate;
            } catch (RuntimeException e) {
                failure = e;
            }
        }
        throw new AssertionError("Token đăng nhập không kiểm được bằng app.jwt.secret", failure);
    }
}
