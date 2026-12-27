package com.example.construction_management.identity.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("app.bootstrap-admin")
public record BootstrapAdminProperties(
        @DefaultValue("") String username,
        @DefaultValue("") String password,
        @DefaultValue("") String email) {
}
