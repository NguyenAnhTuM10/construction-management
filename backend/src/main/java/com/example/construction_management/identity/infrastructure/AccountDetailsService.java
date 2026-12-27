package com.example.construction_management.identity.infrastructure;

import com.example.construction_management.identity.domain.User;
import com.example.construction_management.identity.domain.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Adapter: đưa tài khoản của hệ thống về dạng Spring Security hiểu. */
@Service
@RequiredArgsConstructor
public class AccountDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        return toUserDetails(userRepository.findByUsername(username));
    }

    @Transactional(readOnly = true)
    public UserDetails loadUserById(Long id) {
        return toUserDetails(userRepository.findById(id));
    }

    private UserDetails toUserDetails(Optional<User> account) {
        User user = account.orElseThrow(() -> new UsernameNotFoundException("Không tìm thấy tài khoản"));
        return org.springframework.security.core.userdetails.User.builder()
                .username(user.getUsername())
                .password(user.getPassword())
                .authorities(authoritiesOf(user))
                .accountLocked(user.isLockedOut())
                .build();
    }

    private List<GrantedAuthority> authoritiesOf(User user) {
        if (user.getRole() == null) {
            return List.of();
        }
        return List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().getName().toUpperCase(Locale.ROOT)));
    }
}
