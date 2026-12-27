package com.example.construction_management.identity.application;

import com.example.construction_management.exception.BusinessException;
import com.example.construction_management.exception.ErrorCode;
import com.example.construction_management.identity.domain.User;
import com.example.construction_management.identity.domain.UserRepository;
import com.example.construction_management.shared.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Chỗ duy nhất lấy tài khoản của người đang gọi API. */
@Service
@RequiredArgsConstructor
public class CurrentAccountService {

    private final CurrentUser currentUser;
    private final UserRepository userRepository;

    public User require() {
        return userRepository.findByUsername(currentUser.username())
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_UNAUTHENTICATED));
    }
}
