package com.example.construction_management.shared.web;

import com.example.construction_management.shared.security.AllowedRoles;
import com.example.construction_management.shared.security.AnyAuthenticated;
import com.example.construction_management.shared.security.CurrentUser;
import com.example.construction_management.shared.security.PublicEndpoint;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.lang.reflect.AnnotatedElement;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/**
 * Nơi duy nhất kiểm vai trò của API: đọc {@code @AllowedRoles}, {@code @AnyAuthenticated}, {@code @PublicEndpoint}
 * trên method rồi tới class; không có khai báo nào thì từ chối.
 * Chạy trước khi đọc và kiểm tham số, nên người không có quyền nhận 403 dù gửi dữ liệu sai.
 * HEAD được Spring chuyển tới method GET nên theo đúng quyền của GET.
 */
@Component
@RequiredArgsConstructor
public class EndpointAccessInterceptor implements HandlerInterceptor {

    private final CurrentUser currentUser;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (handler instanceof HandlerMethod method && !isFrameworkHandler(method)) {
            boolean allowed = declaredRule(method.getMethod())
                    .or(() -> declaredRule(method.getBeanType()))
                    .map(BooleanSupplier::getAsBoolean)
                    .orElse(false);
            if (!allowed) {
                throw new AccessDeniedException("Không có quyền gọi API này");
            }
        }
        return true;
    }

    /** Trang lỗi và tài liệu API không phải API nghiệp vụ; việc có mở hay không do SecurityConfig quyết định. */
    private boolean isFrameworkHandler(HandlerMethod method) {
        return ErrorController.class.isAssignableFrom(method.getBeanType())
                || method.getBeanType().getPackageName().startsWith("org.springdoc");
    }

    private Optional<BooleanSupplier> declaredRule(AnnotatedElement element) {
        AllowedRoles roles = AnnotatedElementUtils.findMergedAnnotation(element, AllowedRoles.class);
        if (roles != null) {
            return Optional.of(() -> currentUser.hasAnyRole(roles.value()));
        }
        if (AnnotatedElementUtils.hasAnnotation(element, AnyAuthenticated.class)
                || AnnotatedElementUtils.hasAnnotation(element, PublicEndpoint.class)) {
            return Optional.of(() -> true);
        }
        return Optional.empty();
    }
}
