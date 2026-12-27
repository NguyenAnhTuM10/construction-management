package com.example.construction_management.shared.web;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Nơi duy nhất kiểm vai trò của API: đọc {@code @AllowedRoles}, {@code @AnyAuthenticated}, {@code @PublicEndpoint}
 * trên method rồi tới class; không có khai báo nào thì từ chối.
 * Chạy trước khi đọc và kiểm tham số, nên người không có quyền nhận 403 dù gửi dữ liệu sai.
 */
@Component
public class EndpointAccessInterceptor implements HandlerInterceptor {
    // coder điền: preHandle ném AccessDeniedException; đăng ký trong WebAccessConfig
}
