package com.example.construction_management.identity.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

@ConfigurationProperties("app.jwt")
public record JwtProperties(
        String secret,
        @DefaultValue("24h") Duration accessTokenTtl,
        @DefaultValue("7d") Duration refreshTokenTtl) {
}
