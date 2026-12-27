package com.example.construction_management.identity.infrastructure;

import com.example.construction_management.identity.domain.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/** Ngoài dev: nhắc đổi mật khẩu cho tài khoản mẫu còn sót lại từ bản cũ. */
@Slf4j
@Component
@Profile("!dev")
@Order(3)
@RequiredArgsConstructor
public class DefaultPasswordWarning implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(ApplicationArguments args) {
        List<String> usernames = Arrays.stream(DefaultAccount.values())
                .filter(this::stillUsesDefaultPassword)
                .map(account -> account.username)
                .toList();
        if (!usernames.isEmpty()) {
            log.warn("Các tài khoản còn dùng mật khẩu mặc định, hãy đổi ngay hoặc khóa: {}", usernames);
        }
    }

    private boolean stillUsesDefaultPassword(DefaultAccount account) {
        return userRepository.findByUsername(account.username)
                .map(user -> passwordEncoder.matches(account.password, user.getPassword()))
                .orElse(false);
    }
}
