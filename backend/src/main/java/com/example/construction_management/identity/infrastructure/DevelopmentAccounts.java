package com.example.construction_management.identity.infrastructure;

import com.example.construction_management.identity.domain.RoleRepository;
import com.example.construction_management.identity.domain.User;
import com.example.construction_management.identity.domain.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Tạo tài khoản mẫu còn thiếu ở dev. Tài khoản đã có thì giữ nguyên, kể cả mật khẩu đã đổi. */
@Slf4j
@Component
@Profile("dev")
@Order(1)
@RequiredArgsConstructor
public class DevelopmentAccounts implements ApplicationRunner {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(ApplicationArguments args) {
        for (DefaultAccount account : DefaultAccount.values()) {
            if (!userRepository.existsByUsername(account.username)) {
                create(account);
            }
        }
    }

    private void create(DefaultAccount account) {
        userRepository.save(User.builder()
                .username(account.username)
                .password(passwordEncoder.encode(account.password))
                .email(account.username + "@localhost")
                .role(roleRepository.findByName(account.role.name()).orElseThrow())
                .locked(false)
                .build());
        log.info("Đã tạo tài khoản mẫu {}", account.username);
    }
}
