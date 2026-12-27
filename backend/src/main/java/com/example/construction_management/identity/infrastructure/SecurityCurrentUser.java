package com.example.construction_management.identity.infrastructure;

import com.example.construction_management.shared.security.CurrentUser;
import com.example.construction_management.shared.security.RoleName;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/** Adapter: trả lời "ai đang gọi" từ SecurityContext của Spring Security. */
@Component
public class SecurityCurrentUser implements CurrentUser {

    @Override
    public String username() {
        Authentication authentication = authentication();
        return authentication == null ? null : authentication.getName();
    }

    @Override
    public boolean hasAnyRole(RoleName... roles) {
        Authentication authentication = authentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(granted -> Arrays.stream(roles)
                        .anyMatch(role -> ("ROLE_" + role.name()).equals(granted.getAuthority())));
    }

    private Authentication authentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }
}
