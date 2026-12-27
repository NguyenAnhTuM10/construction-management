package com.example.construction_management.identity.infrastructure;

import com.example.construction_management.identity.domain.RoleRepository;
import com.example.construction_management.identity.domain.User;
import com.example.construction_management.identity.domain.UserRepository;
import com.example.construction_management.shared.security.RoleName;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Tạo ADMIN đầu tiên từ biến môi trường, chỉ khi hệ thống chưa có ADMIN nào. */
@Slf4j
@Component
@Order(2)
@RequiredArgsConstructor
public class BootstrapAdmin implements ApplicationRunner {

    private static final int MINIMUM_PASSWORD_LENGTH = 8;

    private final BootstrapAdminProperties properties;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRoleName(RoleName.ADMIN.name())) {
            return;
        }
        if (properties.username().isBlank()) {
            log.warn("Chưa có tài khoản ADMIN. Đặt BOOTSTRAP_ADMIN_USERNAME và BOOTSTRAP_ADMIN_PASSWORD rồi khởi động lại.");
            return;
        }
        create();
    }

    private void create() {
        String username = properties.username().strip();
        if (properties.password().isBlank() || properties.password().length() < MINIMUM_PASSWORD_LENGTH) {
            throw new IllegalStateException(
                    "BOOTSTRAP_ADMIN_PASSWORD phải có ít nhất " + MINIMUM_PASSWORD_LENGTH + " ký tự");
        }
        if (userRepository.existsByUsername(username)) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_USERNAME trùng với một tài khoản không phải ADMIN");
        }
        String email = properties.email().isBlank() ? username + "@localhost" : properties.email().strip();
        if (userRepository.existsByEmail(email)) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_EMAIL trùng với một tài khoản đã có");
        }
        userRepository.save(User.builder()
                .username(username)
                .password(passwordEncoder.encode(properties.password()))
                .email(email)
                .role(roleRepository.findByName(RoleName.ADMIN.name()).orElseThrow())
                .locked(false)
                .build());
        log.info("Đã tạo tài khoản ADMIN đầu tiên");
    }
}
