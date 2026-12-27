package com.example.construction_management.identity.infrastructure;

import com.example.construction_management.identity.application.TokenService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Đọc access token và nạp lại tài khoản từ database ở mỗi request, để đổi vai trò, khóa, xóa có hiệu lực ngay.
 * Token không dùng được thì request đi tiếp như chưa đăng nhập.
 */
class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final TokenService tokenService;
    private final AccountDetailsService accounts;

    JwtAuthenticationFilter(TokenService tokenService, AccountDetailsService accounts) {
        this.tokenService = tokenService;
        this.accounts = accounts;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        bearerToken(request)
                .flatMap(tokenService::readAccessToken)
                .flatMap(this::usableAccount)
                .ifPresent(account -> SecurityContextHolder.getContext().setAuthentication(
                        new UsernamePasswordAuthenticationToken(account, null, account.getAuthorities())));
        chain.doFilter(request, response);
    }

    private Optional<String> bearerToken(HttpServletRequest request) {
        return Optional.ofNullable(request.getHeader(HttpHeaders.AUTHORIZATION))
                .filter(header -> header.startsWith(BEARER))
                .map(header -> header.substring(BEARER.length()));
    }

    private Optional<UserDetails> usableAccount(String username) {
        try {
            return Optional.of(accounts.loadUserByUsername(username)).filter(UserDetails::isAccountNonLocked);
        } catch (UsernameNotFoundException e) {
            return Optional.empty();
        }
    }
}
