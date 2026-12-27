package com.example.construction_management.identity.infrastructure;

import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.PropertyPlaceholderHelper;

import java.nio.charset.StandardCharsets;
import java.util.Properties;

/** Chặn khởi động khi khóa ký JWT không dùng được. Thông báo lỗi không bao giờ chứa giá trị khóa. */
@Component
public class JwtSecretPolicy {

    private static final int MINIMUM_BYTES = 32;
    /** Khóa từng nằm trong repo công khai, ai cũng ký được token bằng nó. */
    private static final String LEAKED_SECRET = "mySecretKeyForJWTTokenGenerationAndValidation12345678901234567890";

    private final Environment environment;

    public JwtSecretPolicy(Environment environment) {
        this.environment = environment;
    }

    public void check(String secret) {
        if (secret == null || secret.isBlank()) {
            throw reject("chưa được đặt");
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < MINIMUM_BYTES) {
            throw reject("ngắn hơn " + MINIMUM_BYTES + " byte");
        }
        if (environment.acceptsProfiles(Profiles.of("dev"))) {
            return;
        }
        if (LEAKED_SECRET.equals(secret) || developmentSecret().equals(secret)) {
            throw reject("là khóa đã công khai trong mã nguồn");
        }
    }

    /** Giá trị mặc định ghi trong application-dev.yaml, đọc từ file để không phải chép lại ở đây. */
    private String developmentSecret() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application-dev.yaml"));
        Properties properties = yaml.getObject();
        String raw = properties == null ? "" : properties.getProperty("app.jwt.secret", "");
        // Không tra biến môi trường: chỉ lấy phần mặc định sau dấu hai chấm
        return new PropertyPlaceholderHelper("${", "}", ":", null, true).replacePlaceholders(raw, name -> null);
    }

    private IllegalStateException reject(String reason) {
        return new IllegalStateException("Không khởi động được: JWT_SECRET " + reason);
    }
}
